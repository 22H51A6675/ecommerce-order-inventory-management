$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (!$env:DB_PASSWORD) {
    $cred = Get-Credential -UserName root -Message 'Local MySQL password'
    $env:DB_PASSWORD = $cred.GetNetworkCredential().Password
}
if (!$env:JWT_SECRET) {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    $env:JWT_SECRET = [Convert]::ToBase64String($bytes)
}
.\mvnw.cmd spring-boot:run
