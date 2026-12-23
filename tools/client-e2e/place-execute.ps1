# Setup only: puts Execute back at the Theramore dummies without resetting the other test characters.
# Another test character that still stands there summons Execute as companion and dismisses it again;
# the server then saves Execute at that place. Needed when Execute was summoned somewhere else before.
param(
    [string] $Client = (Join-Path $PSScriptRoot '..\..\..\WoW-2.4.3-client'),
    [string] $Who = 'Execute', # any living character of the same login
    [string] $Helper = 'Readiness',
    [int] $Slot = 8,
    [string] $Account = 'tester',
    [string] $Secret = '1234', # local test account, see docs/test-account.md
    [string] $Mcp = 'http://127.0.0.1:18765/mcp'
)
$ErrorActionPreference = 'Stop'
$Client = (Resolve-Path -LiteralPath $Client).Path
$config = Join-Path $Client 'WTF\Config.wtf'
Add-Type -Namespace E2E -Name Win -MemberDefinition @'
[DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, uint m, IntPtr w, IntPtr l);
[DllImport("user32.dll")] public static extern uint MapVirtualKey(uint code, uint type);
'@
function Tool([string] $name, [string] $arguments = '{}') {
    $body = '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"' + $name + '","arguments":' + $arguments + '}}'
    (Invoke-RestMethod -Uri $Mcp -Method Post -Body $body -ContentType 'application/json' -TimeoutSec 10).result.content[0].text
}
function Key([int] $vk) {
    $scan = [int64] ([E2E.Win]::MapVirtualKey($vk, 0)) -shl 16
    [void] [E2E.Win]::PostMessage($window, 0x100, [IntPtr] $vk, [IntPtr] ($scan -bor 1)); Start-Sleep -Milliseconds 60
    [void] [E2E.Win]::PostMessage($window, 0x101, [IntPtr] $vk, [IntPtr] ($scan -bor 0xC0000001L)); Start-Sleep -Milliseconds 60
}
function Text([string] $value) {
    foreach ($c in $value.ToCharArray()) { [void] [E2E.Win]::PostMessage($window, 0x102, [IntPtr] [int] $c, [IntPtr] 1); Start-Sleep -Milliseconds 40 }
}
function Say([string] $line) { Key 0x0D; Start-Sleep -Milliseconds 400; Text $line; Key 0x0D; Start-Sleep -Seconds 3 }

if (Get-Process wowme, Wow -ErrorAction SilentlyContinue) { throw 'A client is already running.' }
$end = (Get-Date).AddSeconds(90)
while ((Tool 'world_status') -notmatch '"online":0\b') { if ((Get-Date) -gt $end) { throw 'Somebody is online.' }; Start-Sleep 1 }
$saved = [IO.File]::ReadAllBytes($config); $process = $null
try {
    $text = [Text.Encoding]::UTF8.GetString($saved) -replace '(?m)^SET lastCharacterIndex .*?(\r?)$', "SET lastCharacterIndex `"$Slot`"`$1"
    [IO.File]::WriteAllText($config, $text)
    $process = Start-Process -FilePath (Join-Path $Client 'wowme.exe') -WorkingDirectory $Client -PassThru
    Start-Sleep -Seconds 25
    $process.Refresh(); $window = $process.MainWindowHandle
    Text $Account; Key 0x09; Text $Secret; Key 0x0D
    Start-Sleep -Seconds 10; Key 0x0D
    $end = (Get-Date).AddSeconds(40)
    while ((Tool 'world_status') -match '"online":0\b') { if ((Get-Date) -gt $end) { throw 'Not in the world.' }; Start-Sleep -Milliseconds 500 }
    Start-Sleep -Seconds 12
    'online: ' + (Tool 'list_online')
    $me = Tool 'inspect_player' "{`"name`":`"$Helper`"}" | ConvertFrom-Json
    if ($me.error) { throw "Not $Helper." }
    "helper at map $($me.map): $($me.x), $($me.y), $($me.z)"
    if ($me.map -ne 1 -or [math]::Abs($me.x + 3689.5) -gt 3 -or [math]::Abs($me.y + 4506) -gt 3) { throw "$Helper is not at the dummies." }
    Say ".companion summon $Who"
    'companions: ' + ((Tool 'inspect_player' "{`"name`":`"$Helper`"}" | ConvertFrom-Json).companions | ConvertTo-Json -Compress)
    Say '.companion dismiss'
    'after dismiss: ' + ((Tool 'inspect_player' "{`"name`":`"$Helper`"}" | ConvertFrom-Json).companions | ConvertTo-Json -Compress)
    Say '/logout'
    $end = (Get-Date).AddSeconds(30)
    while ((Tool 'world_status') -notmatch '"online":0\b' -and (Get-Date) -lt $end) { Start-Sleep -Milliseconds 500 }
} finally {
    if ($process -and !$process.HasExited) { [void] $process.CloseMainWindow(); if (!$process.WaitForExit(15000)) { $process.Kill() } }
    [IO.File]::WriteAllBytes($config, $saved)
}
