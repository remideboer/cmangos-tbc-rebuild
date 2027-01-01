<#
Fills the content database from the world database, and turns it on in the conf file when it was not yet. Run it after
every change of loot or items in the world database, and after an update of the server that brings new tables for the
content. Explanation and the way back: docs/content-database.md

  powershell -ExecutionPolicy Bypass -File tools\fill-content.ps1

The world database is only read, and the server may run: it reads the content when it starts. The script uses the
password of the conf file and never shows it. All or nothing: after a fault the content and the settings are as they
were. With -CheckOnly it writes nothing. Exit code 0 is good.
#>
param(
    [string] $Root = '',
    [string] $Jar = 'tbc-world/target/tbc-world-0.1.0-SNAPSHOT.jar',
    [string] $Conf = 'conf/local-mangosd.conf',
    [string] $New = 'tbccontent',
    [switch] $CheckOnly
)
$ErrorActionPreference = 'Stop'
if (-not $Root) { $Root = Split-Path $PSScriptRoot -Parent }
Set-Location $Root
function Stop-Here([string] $why) { throw "$why The settings are unchanged." }
function Invoke-Sql([string] $sql) {
    $rows = & $mysql @login --batch --skip-column-names "--execute=$sql"
    if ($LASTEXITCODE -ne 0) { Stop-Here 'MySQL refused a query.' }
    return $rows
}
$bytes = [Text.Encoding]::GetEncoding(28591)
$Conf = (Resolve-Path $Conf).Path; $Jar = (Resolve-Path $Jar).Path
$text = [IO.File]::ReadAllText($Conf, $bytes)
$found = [regex]::Matches($text, '(?m)^[ \t]*WorldDatabaseInfo\s*=\s*"(?<host>[^;"]+);(?<port>\d+);(?<user>[^;]+);(?<secret>[^;]*);(?<db>\w+)"[ \t]*(?<end>\r?\n)')
if ($found.Count -ne 1) { Stop-Here 'The conf file must have one line WorldDatabaseInfo.' }
$g = $found[0].Groups
$world = $g['db'].Value
$own = [regex]::Matches($text, '(?m)^[ \t]*ContentDatabaseInfo\s*=\s*"(?<info>[^"]+;(?<db>\w+))"')
if ($own.Count -gt 1) { Stop-Here 'The conf file has more than one line ContentDatabaseInfo.' }
if ($own.Count -eq 1) { $New = $own[0].Groups['db'].Value }
$tool = Get-Command mysql -ErrorAction SilentlyContinue
$mysql = if ($tool) { $tool.Source } else { (Get-ChildItem 'C:\Program Files\MySQL\*\bin' -Filter mysql.exe | Select-Object -First 1).FullName }
if (-not $mysql) { Stop-Here 'mysql is not on this computer.' }
$java = (Get-Command java).Source
$login = @("--host=$($g['host'].Value)", "--port=$($g['port'].Value)", "--user=$($g['user'].Value)", '--default-character-set=utf8mb4')
$info = "$($g['host'].Value);$($g['port'].Value);$($g['user'].Value);$($g['secret'].Value);$New"
try {
    $env:MYSQL_PWD = $g['secret'].Value
    $sum = ('creature', 'gameobject', 'skinning', 'item', 'disenchant', 'prospecting', 'pickpocketing', 'fishing', 'mail', 'reference' |
            ForEach-Object { "(SELECT COUNT(*) FROM $world.${_}_loot_template)" }) -join ' + '
    $old = @(Invoke-Sql "SELECT $sum")[0]
    $oldItems = @(Invoke-Sql "SELECT COUNT(*) FROM $world.item_template")[0]
    Write-Host "In ${world}: $old loot entries, $oldItems items"
    $there = @(Invoke-Sql "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = '$New'")[0]
    Write-Host "Tables in $New now: $there"
    if ($CheckOnly) { Write-Host 'Checked. Nothing was written.'; exit 0 }
    Invoke-Sql "CREATE DATABASE IF NOT EXISTS $New DEFAULT CHARACTER SET utf8mb4" | Out-Null
    if ($own.Count -eq 0) { $env:Mangosd_ContentDatabaseInfo = $info }
    & $java -cp $Jar org.tbc.world.persist.ContentBuilder $Conf
    if ($LASTEXITCODE -ne 0) { Stop-Here 'Filling failed, and nothing of it was kept. The lines above say why.' }
    $now = @(Invoke-Sql "SELECT COUNT(*) FROM $New.loot_entry")[0]
    $nowItems = @(Invoke-Sql "SELECT COUNT(*) FROM $New.item_kind")[0]
    Write-Host "In ${New}: $now loot entries, $nowItems items"
    if ($now -ne $old -or $nowItems -ne $oldItems -or $now -eq '0' -or $nowItems -eq '0') { Stop-Here 'The numbers differ.' }
    if ($own.Count -eq 1) { Write-Host "Done. The conf file already has $New. Restart the world."; exit 0 }
    [IO.File]::WriteAllText($Conf, $text.Insert($found[0].Index + $found[0].Length, "ContentDatabaseInfo = `"$info`"" + $g['end'].Value), $bytes)
    Write-Host "Done. ContentDatabaseInfo is in the conf file, with $New. Restart the world."
}
finally { Remove-Item Env:MYSQL_PWD, Env:Mangosd_ContentDatabaseInfo -ErrorAction SilentlyContinue }
