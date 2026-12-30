param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("ProductCatalog", "UserAuthService", "CartService", "OrderManagementService", "PaymentService", "NotificationService", "jpa-demo", "ServiceDiscovery")]
    [string]$Module,

    [Parameter(Mandatory = $true)]
    [ValidateSet("local", "dev", "aws")]
    [string]$Profile
)

$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot

& .\mvnw.cmd -pl $Module "-Dspring-boot.run.profiles=$Profile" spring-boot:run
exit $LASTEXITCODE
