package com.chandra.ecommerce.controller;

import com.chandra.ecommerce.service.CatalogService;
import java.math.BigDecimal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class CatalogController {
    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/search")
    public CatalogService.Results search(
            @RequestParam(defaultValue="") String name,
            @RequestParam(required=false) BigDecimal minPrice,
            @RequestParam(required=false) BigDecimal maxPrice,
            @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size,
            @RequestParam(defaultValue="productId") String sort,
            @RequestParam(defaultValue="asc") String direction) {
        return catalog.search(name,minPrice,maxPrice,null,page,size,sort,direction);
    }

    @GetMapping("/low-stock")
    public CatalogService.Results lowStock(
            @RequestParam(defaultValue="5") int threshold,
            @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size) {
        return catalog.search("",null,null,threshold,page,size,"quantity","asc");
    }
}
