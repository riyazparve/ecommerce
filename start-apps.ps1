param(
    [ValidateSet("local", "dev", "aws", "uat")]
    [string]$Profile = "local",

    [switch]$DryRun,

    [switch]$Stop
)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
Set-Location -LiteralPath $root

function Import-RootEnvironment {
    $envFile = Join-Path $root ".env"
    if (-not (Test-Path -LiteralPath $envFile)) {
        return
    }

    foreach ($line in Get-Content -LiteralPath $envFile) {
        if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)$') {
            $name = $Matches[1]
            $value = $Matches[2].Trim()
            if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))) {
                $value = $value.Substring(1, $value.Length - 2)
            }
            if (-not (Test-Path "Env:$name") -or [string]::IsNullOrWhiteSpace((Get-Item "Env:$name").Value)) {
                Set-Item "Env:$name" $value
            }
        }
    }
}

function Ensure-JwtSecret {
    if (-not [string]::IsNullOrWhiteSpace($env:JWT_SECRET)) {
        return
    }
    if ($Profile -eq "aws") {
        throw "JWT_SECRET is required for the aws profile. Set it in the environment or root .env file."
    }

    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $rng.GetBytes($bytes)
    }
    finally {
        $rng.Dispose()
    }
    $env:JWT_SECRET = [Convert]::ToBase64String($bytes)

    $envFile = Join-Path $root ".env"
    if (Test-Path -LiteralPath $envFile) {
        Add-Content -LiteralPath $envFile -Value ("JWT_SECRET=" + $env:JWT_SECRET) -Encoding ASCII
    }
    else {
        Set-Content -LiteralPath $envFile -Value ("JWT_SECRET=" + $env:JWT_SECRET) -Encoding ASCII
    }
    Write-Host "Created a local JWT_SECRET in the ignored root .env file."
}

function Test-TcpPort {
    param([string]$HostName, [int]$Port)
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $connect = $client.BeginConnect($HostName, $Port, $null, $null)
        if (-not $connect.AsyncWaitHandle.WaitOne(1000, $false)) {
            return $false
        }
        $client.EndConnect($connect)
        return $true
    }
    catch {
        return $false
    }
    finally {
        $client.Close()
    }
}

Import-RootEnvironment

$registryPath = Join-Path $root ".running-apps.json"
if ($Stop) {
    $trackedApps = @()
    if (Test-Path -LiteralPath $registryPath) {
        $trackedApps = @(Get-Content -LiteralPath $registryPath -Raw | ConvertFrom-Json)
    }
    $processes = @(Get-CimInstance Win32_Process)
    $runnerPath = Join-Path $root "run-app.ps1"
    $knownModules = @(
        "ProductCatalog", "UserAuthService", "CartService", "OrderManagementService",
        "PaymentService", "NotificationService", "ServiceDiscovery", "EcommerceUI"
    )
    foreach ($module in $knownModules) {
        foreach ($process in $processes) {
            if ($process.CommandLine -and $process.CommandLine.Contains($runnerPath) -and
                    $process.CommandLine.Contains("-Module $module") -and
                    -not ($trackedApps | Where-Object { [int]$_.ProcessId -eq $process.ProcessId })) {
                $trackedApps += [PSCustomObject]@{
                    Module = $module
                    ProcessId = [int]$process.ProcessId
                }
            }
        }
    }

    if ($trackedApps.Count -gt 0) {
        $stoppedCount = 0

        foreach ($app in $trackedApps) {
            $rootProcess = $processes | Where-Object { $_.ProcessId -eq [int]$app.ProcessId } | Select-Object -First 1
            $expectedCommand = $rootProcess -and $rootProcess.CommandLine -and
                $rootProcess.CommandLine.Contains($runnerPath) -and
                $rootProcess.CommandLine.Contains("-Module $($app.Module)")
            if (-not $expectedCommand) {
                Write-Warning "Skipping PID $($app.ProcessId): it is no longer the tracked $($app.Module) launcher."
                continue
            }

            if ($DryRun) {
                Write-Host "Would stop $($app.Module) and its child processes (PID $($app.ProcessId))."
                $stoppedCount++
                continue
            }

            $frontier = @([int]$app.ProcessId)
            $descendants = @()
            while ($frontier.Count -gt 0) {
                $children = @($processes | Where-Object { $_.ParentProcessId -in $frontier })
                if ($children.Count -eq 0) {
                    break
                }
                $descendants += $children
                $frontier = @($children | ForEach-Object { [int]$_.ProcessId })
            }

            $processIds = @($descendants | ForEach-Object { [int]$_.ProcessId }) + [int]$app.ProcessId
            foreach ($processId in ($processIds | Select-Object -Unique)) {
                if ($processId -ne $PID) {
                    Stop-Process -Id $processId -Force -ErrorAction SilentlyContinue
                }
            }
            Write-Host "Stopped $($app.Module) (PID $($app.ProcessId)) and its child processes."
            $stoppedCount++
        }

        if (-not $DryRun) {
            if (Test-Path -LiteralPath $registryPath) {
                Remove-Item -LiteralPath $registryPath -Force
            }
        }
        Write-Host "Stopped $stoppedCount tracked application process tree(s)."
    }
    else {
        Write-Host "No locally launched application processes were found."
    }

    if ($DryRun) {
        Write-Host "Would run: docker compose down (preserving database volumes)."
        exit 0
    }

    if (Get-Command docker -ErrorAction SilentlyContinue) {
        & docker info *> $null
        if ($LASTEXITCODE -eq 0) {
            & docker compose down
            if ($LASTEXITCODE -ne 0) {
                throw "Could not stop the Docker Compose services."
            }
        }
        else {
            Write-Host "Docker is stopped; skipped Docker Compose shutdown."
        }
    }
    else {
        Write-Host "Docker is unavailable or stopped; skipped Docker Compose shutdown."
    }
    exit 0
}

if (-not $DryRun) {
    Ensure-JwtSecret
}

if ($Profile -eq "uat") {
    if ($DryRun) {
        Write-Host "Would run: docker compose up --build -d"
        exit 0
    }
    if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
        throw "Docker was not found. Install Docker Desktop and ensure docker is on PATH."
    }
    & docker info *> $null
    if ($LASTEXITCODE -ne 0) {
        throw "Docker is not running. Start Docker Desktop and try again."
    }
    & docker compose up --build -d
    if ($LASTEXITCODE -ne 0) {
        throw "Docker Compose failed to start the UAT applications."
    }
    & docker compose ps
    Write-Host "`nUAT applications started. View logs with 'docker compose logs -f' and stop them with 'docker compose down'."
    exit 0
}

if (-not (Test-Path -LiteralPath (Join-Path $root "mvnw.cmd"))) {
    throw "Maven wrapper not found at the repository root."
}

if (-not $DryRun -and $Profile -eq "dev" -and -not (Test-TcpPort -HostName "localhost" -Port 3306)) {
    throw "The dev profile requires local MySQL on port 3306. Start MySQL before launching the applications."
}

if ($Profile -eq "aws") {
    $requiredVariables = @(
        "DB_URL",
        "DB_USERNAME",
        "EUREKA_CLIENT_SERVICEURL_DEFAULTZONE",
        "PRODUCT_CATALOG_URL",
        "CART_SERVICE_URL",
        "PAYMENT_SERVICE_URL",
        "SPRING_KAFKA_BOOTSTRAP_SERVERS",
        "JWT_SECRET"
    )
    $missing = @($requiredVariables | Where-Object { [string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($_)) })
    if ($missing.Count -gt 0) {
        throw "The aws profile requires these environment variables: $($missing -join ', '). Set them in the process environment or root .env file."
    }
}

$runner = Join-Path $root "run-app.ps1"
if (Test-Path -LiteralPath $registryPath) {
    $existingApps = @(Get-Content -LiteralPath $registryPath -Raw | ConvertFrom-Json)
    $processes = @(Get-CimInstance Win32_Process)
    $activeApps = @(
        foreach ($app in $existingApps) {
            $existingProcess = $processes | Where-Object { $_.ProcessId -eq [int]$app.ProcessId } | Select-Object -First 1
            if ($existingProcess -and $existingProcess.CommandLine -and
                    $existingProcess.CommandLine.Contains($runner) -and
                    $existingProcess.CommandLine.Contains("-Module $($app.Module)")) {
                $app.Module
            }
        }
    )
    if ($activeApps.Count -gt 0) {
        throw "These applications are already running: $($activeApps -join ', '). Run .\start-apps.ps1 -Stop before starting them again."
    }
    Remove-Item -LiteralPath $registryPath -Force
}

$windowsPowerShell = (Get-Process -Id $PID).Path
$modules = @(
    "ServiceDiscovery",
    "ProductCatalog",
    "UserAuthService",
    "CartService",
    "OrderManagementService",
    "PaymentService",
    "NotificationService",
    "EcommerceUI"
)

Write-Host "Starting ecommerce applications with profile '$Profile'. Each app opens in its own PowerShell window."
if ($Profile -eq "local") {
    Write-Host "Local profile uses H2; data is temporary. Eureka is started for service registration; Kafka-backed notification flows require a separate broker."
}
elseif ($Profile -eq "dev") {
    Write-Host "Dev profile uses local MySQL; configured database users must be allowed to create databases."
}
else {
    Write-Host "AWS profile uses the database, Eureka, Kafka, and service URLs supplied in the environment or root .env."
}

foreach ($module in $modules) {
    if ($DryRun) {
        Write-Host ("Would start {0}: .\mvnw.cmd -pl {0} -Dspring-boot.run.profiles={1} spring-boot:run" -f $module, $Profile)
        continue
    }

    $arguments = "-NoExit -NoProfile -ExecutionPolicy Bypass -File `"$runner`" -Module $module -Profile $Profile"
    $process = Start-Process -FilePath $windowsPowerShell -ArgumentList $arguments -WorkingDirectory $root -PassThru
    $trackedApps = @()
    if (Test-Path -LiteralPath $registryPath) {
        $trackedApps = @(Get-Content -LiteralPath $registryPath -Raw | ConvertFrom-Json)
    }
    $trackedApps = @($trackedApps | Where-Object { $_.Module -ne $module })
    $trackedApps += [PSCustomObject]@{
        Module = $module
        Profile = $Profile
        ProcessId = $process.Id
    }
    ConvertTo-Json -InputObject @($trackedApps) -Depth 3 | Set-Content -LiteralPath $registryPath -Encoding ASCII
    Write-Host ("Started {0} (PowerShell PID {1})" -f $module, $process.Id)

    if ($module -eq "ServiceDiscovery" -and $Profile -ne "local") {
        $port = 8761
        if (-not [string]::IsNullOrWhiteSpace($env:SERVICE_DISCOVERY_PORT)) {
            $port = [int]$env:SERVICE_DISCOVERY_PORT
        }
        $ready = $false
        for ($attempt = 0; $attempt -lt 60; $attempt++) {
            if (Test-TcpPort -HostName "localhost" -Port $port) {
                $ready = $true
                break
            }
            Start-Sleep -Seconds 1
        }
        if (-not $ready) {
            throw "ServiceDiscovery did not start listening on port $port. Check its PowerShell window before continuing."
        }
    }
}

if ($DryRun) {
    Write-Host "`nDry run complete; no applications were started."
}
else {
    Write-Host "`nAll application launchers have started. Stop each app with Ctrl+C in its PowerShell window."
}
