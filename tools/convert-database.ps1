<#
Moves the characters from the tables of CMaNGOS to the game database of this server. Explanation and the way back:
docs/game-database.md

Run it in a PowerShell window, from the folder tbc-server, with the world and auth stopped and the project built:

  powershell -ExecutionPolicy Bypass -File tools\convert-database.ps1

It asks for the database password, or takes that of the conf file with -PasswordFromConf, and never shows it. It makes a backup, fills the new database, compares the
two, and only then changes CharacterDatabaseInfo in the conf file. With -CheckOnly it looks whether all of that can be
done, also while the server runs, and writes nothing. It stops at the first thing that is wrong. The old
database is only read.
#>
param(
    [string] $Conf = 'conf\local-mangosd.conf',
    [string] $New = 'tbcgame',
    [string] $BackupDir = '..\database_backup',
    [string] $Jar = 'tbc-world\target\tbc-world-0.1.0-SNAPSHOT.jar',
    [string] $MySqlBin = '',
    [switch] $PasswordFromConf,
    [switch] $CheckOnly
)
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)

function Stop-Here([string] $why) { throw "$why Nothing was switched: the server still uses the old database." }

function Find-Tool([string] $name) {
    if ($MySqlBin) { return (Get-Command (Join-Path $MySqlBin $name)).Source }
    $found = Get-Command $name -ErrorAction SilentlyContinue
    if ($found) { return $found.Source }
    $found = Get-ChildItem 'C:\Program Files\MySQL\*\bin' -Filter "$name.exe" -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $found) { Stop-Here "$name is not on this computer." }
    return $found.FullName
}

function Invoke-Sql([string] $sql) {
    $rows = & $mysql @login --batch --skip-column-names "--execute=$sql"
    if ($LASTEXITCODE -ne 0) { Stop-Here 'MySQL refused a query.' }
    return $rows
}

# --- Look before doing anything ---
$line = 'CharacterDatabaseInfo\s*=\s*"?(?<host>[^;"]+);(?<port>\d+);(?<user>[^;]+);(?<secret>[^;]*);(?<db>\w+)"?'
if (-not (Test-Path $Conf)) { Stop-Here "$Conf is missing." }
$Conf = (Resolve-Path $Conf).Path
# Latin 1 gives back every byte as it was.
$bytes = [Text.Encoding]::GetEncoding(28591)
$confText = [IO.File]::ReadAllText($Conf, $bytes)
$found = [regex]::Matches($confText, "(?m)^[ \t]*$line")
if ($found.Count -ne 1) { Stop-Here "$Conf must have one line CharacterDatabaseInfo." }
$hostName = $found[0].Groups['host'].Value; $port = $found[0].Groups['port'].Value
$user = $found[0].Groups['user'].Value; $old = $found[0].Groups['db'].Value
if ($old -eq $New) { Stop-Here "$Conf already uses $New." }
if ($New -notmatch '^\w+$') { Stop-Here "$New is not a name for a database." }
if (-not (Test-Path $Jar)) { Stop-Here "$Jar is missing: build the server first." }
if (-not (Test-Path $BackupDir)) { Stop-Here "The folder $BackupDir is missing." }
$Jar = (Resolve-Path $Jar).Path
$java = (Get-Command java).Source
$mysql = Find-Tool 'mysql'; $mysqldump = Find-Tool 'mysqldump'
foreach ($busy in 3724, 8085) {
    $client = New-Object Net.Sockets.TcpClient
    try { $client.Connect('127.0.0.1', $busy); $open = $true } catch { $open = $false } finally { $client.Dispose() }
    if ($open -and $CheckOnly) { Write-Host "Port ${busy}: a server is running. That is fine for a check." }
    elseif ($open) { Stop-Here "A server still listens on port $busy. Stop auth and world first, so every character is saved." }
}

Write-Host "From $old to $New on ${hostName}:$port, as $user."
Write-Host 'What you play afterwards is only in the new database. If you go back later, that is lost.'
if ($PasswordFromConf) { $password = $found[0].Groups['secret'].Value }
else {
    $secure = Read-Host "Password of the database user $user" -AsSecureString
    $password = (New-Object Net.NetworkCredential('', $secure)).Password
}
if ($password.Contains(';')) { Stop-Here 'A password with ; does not fit in the settings of the server.' }
$login = @("--host=$hostName", "--port=$port", "--user=$user", '--default-character-set=utf8mb4')
try {
    $env:MYSQL_PWD = $password

    # Empty tables may be left of a conversion that failed.
    $has = "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = '$New' AND table_name = 'player_character'"
    if (@(Invoke-Sql $has)[0] -ne '0' -and @(Invoke-Sql "SELECT COUNT(*) FROM $New.player_character")[0] -ne '0') {
        Stop-Here "The database $New already has characters. Look at what is in it first."
    }
    if ($CheckOnly) {
        Write-Host "MySQL $(@(Invoke-Sql 'SELECT VERSION()')[0]), $(@(Invoke-Sql "SELECT COUNT(*) FROM $old.characters")[0]) characters"
        Invoke-Sql 'SHOW GRANTS' | Where-Object { $_ -match ' ON \*\.\* ' } | ForEach-Object { $_ -replace 'IDENTIFIED.*', '' }
        & $java -version
        & $mysqldump --version
        Write-Host 'Checked. Nothing was written.'
        return
    }
    if (@(Invoke-Sql "SELECT COUNT(*) FROM $old.characters WHERE online <> 0")[0] -ne '0') {
        Stop-Here 'A character is still marked as online. Start the old world and stop it again.'
    }

    # --- Backup ---
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $backup = Join-Path (Resolve-Path $BackupDir).Path "$old-$stamp.sql"
    Write-Host "1/4 Backup: $backup"
    & $mysqldump @login --single-transaction --quick --no-tablespaces "--result-file=$backup" $old
    if ($LASTEXITCODE -ne 0) { Stop-Here 'The backup failed.' }
    if ((Get-Content $backup -Tail 1) -notlike '-- Dump completed*') { Stop-Here 'The backup is not complete.' }

    # --- Convert ---
    Write-Host "2/4 Convert"
    Invoke-Sql "CREATE DATABASE IF NOT EXISTS $New DEFAULT CHARACTER SET utf8mb4" | Out-Null
    $report = Join-Path (Resolve-Path $BackupDir).Path "$old-$stamp-report.txt"
    $env:Mangosd_CharacterDatabaseInfo = "$hostName;$port;$user;$password;$New"
    & $java -cp $Jar org.tbc.world.persist.CmangosConverter $Conf $old | Set-Content $report -Encoding UTF8
    if ($LASTEXITCODE -ne 0) { Stop-Here 'The conversion failed, and nothing of it was kept.' }
    Get-Content $report | ForEach-Object { if ($_.Length -gt 160) { $_.Substring(0, 160) + ' ...' } else { $_ } }
    Write-Host "All of it: $report"

    # --- Compare, with queries that share nothing with the converter ---
    Write-Host "3/4 Compare every character"
    $mine = "guid IN (SELECT guid FROM $old.characters)"
    $facts = [ordered]@{
        'money' = "SELECT guid k, money v FROM $old.characters", "SELECT id k, money v FROM $New.player_character"
        'level' = "SELECT guid k, level v FROM $old.characters", "SELECT id k, level v FROM $New.player_character"
        'items worn, in bags and in the bank' =
            "SELECT i.guid k, COUNT(*) v FROM $old.character_inventory i JOIN $old.item_instance x ON x.guid = i.item WHERE i.$mine GROUP BY i.guid",
            "SELECT owner_id k, COUNT(*) v FROM $New.item WHERE owner_id > 0 AND place IN ('carried', 'in_bag') GROUP BY owner_id"
        'pieces of those items' =
            "SELECT i.guid k, SUM(x.count) v FROM $old.character_inventory i JOIN $old.item_instance x ON x.guid = i.item WHERE i.$mine GROUP BY i.guid",
            "SELECT owner_id k, SUM(stack) v FROM $New.item WHERE owner_id > 0 AND place IN ('carried', 'in_bag') GROUP BY owner_id"
        'letters' =
            "SELECT receiver k, COUNT(*) v FROM $old.mail WHERE cod = 0 AND receiver IN (SELECT guid FROM $old.characters) GROUP BY receiver",
            "SELECT owner_id k, COUNT(*) v FROM $New.mail WHERE owner_id > 0 GROUP BY owner_id"
        'money in letters' =
            "SELECT receiver k, SUM(money) v FROM $old.mail WHERE cod = 0 AND receiver IN (SELECT guid FROM $old.characters) GROUP BY receiver",
            "SELECT owner_id k, SUM(money) v FROM $New.mail WHERE owner_id > 0 GROUP BY owner_id"
        'cash on delivery' =
            "SELECT 0 k, COUNT(*) v FROM $old.mail WHERE cod > 0 AND receiver IN (SELECT guid FROM $old.characters)",
            "SELECT 0 k, COUNT(*) v FROM $New.parcel"
        'auctions' = "SELECT 0 k, COUNT(*) v FROM $old.auction", "SELECT 0 k, COUNT(*) v FROM $New.auction"
    }
    $wrong = 0
    foreach ($fact in $facts.Keys) {
        $before, $after = $facts[$fact]
        $different = @(Invoke-Sql ("SELECT CONCAT('character ', k, ': ', SUM(a), ' became ', SUM(b)) FROM (SELECT k, v a, 0 b " +
                "FROM ($before) o UNION ALL SELECT k, 0, v FROM ($after) n) both_sides GROUP BY k HAVING SUM(a) <> SUM(b)"))
        if ($different.Count -eq 0) { Write-Host "  the same: $fact" }
        else { $wrong++; Write-Host "  DIFFERENT: $fact"; $different | Select-Object -First 20 | ForEach-Object { Write-Host "    $_" } }
    }
    $count = @(Invoke-Sql "SELECT (SELECT COUNT(*) FROM $old.characters) = (SELECT COUNT(*) FROM $New.player_character)")[0]
    if ($count -ne '1') { $wrong++; Write-Host '  DIFFERENT: the number of characters' }
    if ($wrong -gt 0) { Stop-Here "$wrong comparisons differ." }

    # --- Switch ---
    Write-Host "4/4 $Conf now uses $New"
    $db = $found[0].Groups['db']
    $changed = $confText.Remove($db.Index, $db.Length).Insert($db.Index, $New)
    [IO.File]::WriteAllText($Conf, $changed, $bytes)
    Write-Host "Done. Start the server. $old is as it was; the way back is in docs/game-database.md."
}
finally {
    Remove-Item Env:MYSQL_PWD, Env:Mangosd_CharacterDatabaseInfo -ErrorAction SilentlyContinue
}
