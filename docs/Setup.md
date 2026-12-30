# Run locally

## Windows quick start

Extract the archive to a new directory. Open PowerShell in the directory containing pom.xml. Use JDK 21 and an internet connection for the first Maven download. Stop the previous server with Ctrl+C in its own terminal if it occupies port 8080.

1. Run `.\mvnw.cmd test`. The tests use a private, disposable H2 database and test signing key.
2. In the MySQL client run `CREATE DATABASE ecommerce_demo;` once for a clean, isolated demo.
3. In PowerShell run the following commands.

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/ecommerce_demo'
.\start-local.ps1
```

The script uses DB_PASSWORD if already set or prompts for it. DB_USER defaults to root. It generates a temporary JWT_SECRET if missing. A new signing key invalidates old tokens. Keep the terminal open. If PowerShell prevents script execution, review the file with Get-Content and run its commands individually in the project directory.

**Existing database** — Without DB_URL the application uses ecommerce_db and Hibernate updates its schema on startup. Back it up before connecting. This adds shop_accounts and a nullable orders.owner_id. Orders without an owner stay admin-only. Product deletion remains permanent and referenced products are protected by the foreign key. Never run the old and new versions against the same database simultaneously.

## First account and admin demo

In a second PowerShell window use a new local-only test password of 8 to 72 ASCII characters. Avoid real credentials.

```powershell
$api = 'http://127.0.0.1:8080/api'
$cred = Get-Credential -UserName 'demo@example.com' -Message 'Choose a local demo password'
$body = @{email=$cred.UserName; password=$cred.GetNetworkCredential().Password} | ConvertTo-Json
Invoke-RestMethod "$api/auth/register" -Method Post -ContentType application/json -Body $body
```

Registration creates customers only. To grant the demo user admin rights, verify the email and run this once in MySQL on the demo schema.

```sql
UPDATE ecommerce_demo.shop_accounts SET admin = TRUE WHERE email = 'demo@example.com';
```

Back in the second PowerShell window, log in after promotion.

```powershell
$login = Invoke-RestMethod "$api/auth/login" -Method Post -ContentType application/json -Body $body
$headers = @{Authorization="Bearer $($login.token)"}
$product = Invoke-RestMethod "$api/products" -Method Post -Headers $headers -ContentType application/json -Body '{"name":"Mouse","price":700,"quantity":10}'
$cart = @{productId=$product.productId;quantity=2} | ConvertTo-Json
$order = Invoke-RestMethod "$api/orders" -Method Post -Headers $headers -ContentType application/json -Body $cart
$order | ConvertTo-Json -Depth 5
Invoke-RestMethod "$api/products/$($product.productId)"
Invoke-RestMethod "$api/orders/$($order.orderId)/cancel" -Method Put -Headers $headers
Invoke-RestMethod "$api/products/$($product.productId)"
```

Expected total 1400. Stock goes from 10 to 8 to 10. A repeated cancellation returns 409. Register a second email without promoting it to test customer permissions.

## Upgrade from v2 on Windows

Extract v3 next to v2. Do not overwrite your previous folder. Keep MySQL running. Stop the v2 server with Ctrl+C. In that same PowerShell window, change into the new folder containing pom.xml. This preserves DB_PASSWORD and JWT_SECRET. Run these lines in PowerShell, never at the mysql prompt.

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/ecommerce_demo'
if (!$env:DB_PASSWORD) {
    $env:DB_PASSWORD = (Get-Credential -UserName root -Message 'MySQL password').GetNetworkCredential().Password
}
if (!$env:JWT_SECRET) {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    $env:JWT_SECRET = [Convert]::ToBase64String($bytes)
}
.\mvnw.cmd test
if ($LASTEXITCODE -eq 0) { .\mvnw.cmd spring-boot:run }
```

Existing v2 accounts and orders use the same schema. Skip database creation and registration when upgrading. Log in again for a fresh token. Never share the token or paste it into a screenshot.

## Scope and deployment

Local backend only. No cart, payment provider, refresh tokens, email verification or courier integration. The app binds to loopback by default. Use a dedicated database account, reviewed schema migrations, HTTPS, managed signing secrets and login throttling before any public deployment. To build a local executable JAR run `.\mvnw.cmd clean package`, then run `java -jar target/ecommerce-0.0.1-SNAPSHOT.jar` with DB_PASSWORD, DB_URL and JWT_SECRET set. Never commit secrets.

