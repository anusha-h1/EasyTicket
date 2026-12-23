# Run from the project root with PowerShell 7. Uses your development MySQL instance.
[CmdletBinding()]
param(
 [int]$ApiPort=8080,[int]$WebPort=5173,[int]$DatabasePort=3306,
 [string]$DatabaseUser="easyticket"
)
$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
$env:DB_HOST="127.0.0.1"
$env:DB_NAME="easyticket_db"
$env:DB_PORT="$DatabasePort"
$env:DB_USER=$DatabaseUser
if(-not $env:DB_PASSWORD){$env:DB_PASSWORD=Read-Host 'MySQL password' -MaskInput}
if(-not $env:DEMO_PASSWORD){$env:DEMO_PASSWORD=Read-Host 'Demo password (first run sets it, use 8+ characters including a number)' -MaskInput}
$env:JWT_SECRET=[guid]::NewGuid().ToString('N')+[guid]::NewGuid().ToString('N')
$env:SPRING_PROFILES_ACTIVE='dev'
$env:SERVER_ADDRESS='127.0.0.1'
$env:SERVER_PORT="$ApiPort"
$env:FRONTEND_URL="http://127.0.0.1:$WebPort"
$env:API_TARGET="http://127.0.0.1:$ApiPort"
foreach($port in @($ApiPort,$WebPort)){
 if(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue){throw "Port $port is busy. Supply -ApiPort and -WebPort overrides."}
}
Push-Location frontend
try{
 if(-not(Test-Path node_modules/.bin/vite.cmd)){
  npm.cmd ci
  if($LASTEXITCODE){throw 'npm ci failed'}
 }
}finally{Pop-Location}
Push-Location backend
try{
 mvn.cmd -B -ntp package -DskipTests
 if($LASTEXITCODE){throw 'Build failed. Check JAVA_HOME and Maven.'}
 $java=if($env:JAVA_HOME){Join-Path $env:JAVA_HOME 'bin/java.exe'}else{(Get-Command java.exe).Source}
 $server=Start-Process -FilePath $java -ArgumentList '-jar','target/easyticket-backend-1.0.0.jar' -WindowStyle Hidden -PassThru -RedirectStandardOutput "$PSScriptRoot/backend/preview.log" -RedirectStandardError "$PSScriptRoot/backend/preview-errors.log"
}finally{Pop-Location}
try{
 $ready=$false
 for($i=0;$i -lt 120;$i++){
  if($server.HasExited){throw 'Spring stopped. Check backend/preview.log and preview-errors.log'}
  try{
   $catalog=Invoke-RestMethod "$env:API_TARGET/api/catalog" -TimeoutSec 3
   if($catalog.categories.Count -gt 0){$ready=$true;break}
  }catch{}
  Start-Sleep -Seconds 2
 }
 if(-not $ready){throw 'Catalog unavailable. Check backend/preview.log'}
 Write-Host "EasyTicket at $env:FRONTEND_URL. Stop with Ctrl+C."
 Set-Location frontend
 npm.cmd run dev -- --host 127.0.0.1 --port $WebPort
}finally{
 if(-not $server.HasExited){Stop-Process -InputObject $server}
 Set-Location $PSScriptRoot
}
