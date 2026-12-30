package com.chandra.ecommerce;

import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
class EcommerceApplicationTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate db;
    final HttpClient client = HttpClient.newHttpClient();
    final ObjectMapper mapper = new ObjectMapper();

    JsonNode call(String method, String path, String token, String body, int status) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/"+path));
        if (!token.isEmpty()) b.header("Authorization","Bearer "+token);
        var req = b.header("Content-Type","application/json")
            .method(method,HttpRequest.BodyPublishers.ofString(body)).build();
        var response = client.send(req,HttpResponse.BodyHandlers.ofString());
        assertEquals(status,response.statusCode(),method+" "+path);
        return response.body().isBlank() ? null : mapper.readTree(response.body());
    }

    String account(String name, boolean admin) throws Exception {
        String email = name+"@example.com";
        String data = "{\"email\":\""+email+"\",\"password\":\"local-test-only\"}";
        call("POST","auth/register","",data,201);
        if (admin) db.update("update shop_accounts set admin=true where email=?",email);
        return call("POST","auth/login","",data,200).get("token").asString();
    }

    @Test void checkout() throws Exception {
        String admin = account("admin",true);
        String me = account("alice",false);
        String other = account("bob",false);
        String item = "{\"name\":\"Book\",\"price\":25,\"quantity\":3}";
        call("GET","orders","","",401);
        call("POST","products",me,item,403);
        long id = call("POST","products",admin,item,201).get("productId").asLong();
        String request = "{\"productId\":"+id+",\"quantity\":2}";
        var order = call("POST","orders",me,request,201);
        assertEquals(50,order.get("totalAmount").asInt());
        String path = "orders/"+order.get("orderId").asLong();
        call("GET",path,other,"",404);
        call("PUT",path+"/cancel",other,"",404);
        assertEquals(0,call("GET","orders",other,"",200).size());
        call("POST","orders",other,request,409);
        assertEquals(1,call("GET","products/"+id,"","",200).get("quantity").asInt());
        call("PUT",path+"/cancel",me,"",200);
        call("PUT",path+"/cancel",me,"",409);
        assertEquals(3,call("GET","products/"+id,"","",200).get("quantity").asInt());
        call("PUT","products/"+id,admin,item.replace("}",",\"version\":0}"),409);
        call("GET","products/9999","","",404);
    }

    @Test void fulfilment() throws Exception {
        String admin = account("manager",true);
        String me = account("buyer",false);
        String item = "{\"name\":\"Pen\",\"price\":10,\"quantity\":1}";
        long id = call("POST","products",admin,item,201).get("productId").asLong();
        String data = "{\"productId\":"+id+",\"quantity\":1}";
        String path = "orders/"+call("POST","orders",me,data,201).get("orderId").asLong();
        call("PATCH",path+"/status",me,"{\"status\":\"CONFIRMED\"}",403);
        call("PATCH",path+"/status",admin,"{\"status\":\"SHIPPED\"}",409);
        for (String state : new String[]{"CONFIRMED","SHIPPED","DELIVERED"})
            call("PATCH",path+"/status",admin,"{\"status\":\""+state+"\"}",200);
        call("PUT",path+"/cancel",me,"",409);
    }

    @Test void lastItemCannotBeSoldTwice() throws Exception {
        String admin = account("stockmanager",true);
        String me = account("lastbuyer",false);
        String item = "{\"name\":\"Last unit\",\"price\":10,\"quantity\":1}";
        long id = call("POST","products",admin,item,201).get("productId").asLong();
        var request = HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/orders"))
            .header("Authorization","Bearer "+me).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{\"productId\":"+id+",\"quantity\":1}")).build();
        var a = client.sendAsync(request,HttpResponse.BodyHandlers.discarding());
        var b = client.sendAsync(request,HttpResponse.BodyHandlers.discarding());
        var codes = java.util.stream.IntStream.of(a.get().statusCode(),b.get().statusCode()).sorted().toArray();
        assertArrayEquals(new int[]{201,409},codes);
        assertEquals(0,call("GET","products/"+id,"","",200).get("quantity").asInt());
    }

    @Test void rejectInvalidRequests() throws Exception {
        String me = account("tester",false);
        call("POST","auth/login","","{\"email\":\"tester@example.com\",\"password\":\"wrong123\"}",401);
        call("GET","orders","invalid-token","",401);
        call("POST","orders",me,"{\"productId\":1,\"quantity\":-1}",400);
        call("POST","products",me,"{}",403);
    }

    @Test void catalog() throws Exception {
        String admin = account("catalog",true);
        String customer = account("reader",false);
        for (int i=1;i<=3;i++)
            call("POST","products",admin,"{\"name\":\"TestScreen"+i+"\",\"price\":"+i+",\"quantity\":"+i+"}",201);
        var results = call("GET","products/search?name=SCREEN&minPrice=2&maxPrice=3&sort=price&direction=desc&size=1&page=1","","",200);
        assertEquals(2,results.get("totalItems").asInt());
        assertEquals("TestScreen2",results.get("items").get(0).get("name").asString());
        call("GET","products/search?minPrice=10&maxPrice=2","","",400);
        call("GET","products/search?size=101","","",400);
        call("GET","products/search?sort=bad","","",400);
        call("GET","products/low-stock",customer,"",403);
        call("GET","products/low-stock","","",401);
        var low = call("GET","products/low-stock?threshold=2",admin,"",200);
        boolean found = false;
        for (var item : low.get("items")) {
            assertTrue(item.get("quantity").asInt() <= 2);
            if (item.get("name").asString().equals("TestScreen2")) found = true;
        }
        assertTrue(found);
        assertTrue(call("GET","products","","",200).isArray());
    }

    @Test void documentation() throws Exception {
        for (String path : new String[]{"docs.html","openapi.json","webjars/swagger-ui/5.21.0/swagger-ui-bundle.js","webjars/swagger-ui/5.21.0/swagger-ui.css"}) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/"+path)).build();
            var response = client.send(request,HttpResponse.BodyHandlers.ofString());
            assertEquals(200,response.statusCode(),path);
            if (path.equals("openapi.json"))
                assertTrue(mapper.readTree(response.body()).get("paths").has("/api/products/search"));
        }
    }
}
