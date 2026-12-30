# Did a round leave the client of the player alone? Before the round: player-watch.ps1 -Before before.json; after it: player-watch.ps1 -After before.json.
# It only looks: at the processes in the folder of the player, their windows, the files that the client reads and the list of who is online.
param(
    [string] $Before = '', # writes how it is now to this file
    [string] $After = '', # compares with this file
    [string] $Client = (Join-Path $PSScriptRoot '..\..\..\WoW-2.4.3-client'),
    [string] $Mcp = 'http://127.0.0.1:18765/mcp'
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'others.ps1')

# What is no longer as it was. A window that moved can be the player's own work, and so can files after a logout: this names what to look at.
function PlayerDifferences($then, $now) {
    foreach ($client in @($then.Clients)) {
        $same = @($now.Clients | Where-Object { $_ -and $_.Id -eq $client.Id -and $_.Started -eq $client.Started })
        if (!$same.Count) { "client $($client.Id) is gone"; continue }
        if (!$same[0].Answers) { "client $($client.Id) does not answer" }
        if ($same[0].Window -ne $client.Window) { "the window of client $($client.Id) went from $($client.Window) to $($same[0].Window)" }
    }
    foreach ($name in @($then.Online)) { if ($name -and $name -notin @($now.Online)) { "$name is not in the world any more" } }
    $files = @{}; foreach ($file in @($now.Files)) { if ($file) { $files[$file.Path] = $file.Written } }
    foreach ($file in @($then.Files)) {
        if (!$file) { continue }
        if (!$files.ContainsKey($file.Path)) { "$($file.Path) is gone" } elseif ($files[$file.Path] -ne $file.Written) { "$($file.Path) was written" }
        $files.Remove($file.Path)
    }
    foreach ($path in @($files.Keys | Sort-Object)) { "$path is new" }
}
if (!$Before -and !$After) { return }

Add-Type -Namespace E2E -Name Look -MemberDefinition @'
[StructLayout(LayoutKind.Sequential)] public struct Rect { public int Left, Top, Right, Bottom; }
[DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out Rect r);
'@
function PlayerNow {
    $folder = (Resolve-Path -LiteralPath $Client).Path.TrimEnd('\')
    $all = @(Get-Process wowme, Wow -ErrorAction SilentlyContinue)
    $ids = @(ClientsIn @($all | Select-Object Id, Path) $folder)
    $clients = foreach ($process in $all | Where-Object Id -in $ids) {
        $rect = New-Object E2E.Look+Rect
        [void] [E2E.Look]::GetWindowRect($process.MainWindowHandle, [ref] $rect)
        [pscustomobject]@{ Id = $process.Id; Started = $process.StartTime.ToString('s'); Answers = $process.Responding; Window = "$($rect.Left),$($rect.Top),$($rect.Right),$($rect.Bottom)" }
    }
    $files = foreach ($part in 'WTF', 'Interface', 'Errors') {
        $path = Join-Path $folder $part
        if (Test-Path -LiteralPath $path) { Get-ChildItem -LiteralPath $path -Recurse -File | ForEach-Object { [pscustomobject]@{ Path = $_.FullName.Substring($folder.Length + 1); Written = $_.LastWriteTimeUtc.ToString('o') } } }
    }
    $body = '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"list_online","arguments":{}}}'
    $online = (Invoke-RestMethod -Uri $Mcp -Method Post -Body $body -ContentType 'application/json' -TimeoutSec 10).result.content[0].text
    [pscustomobject]@{ Clients = @($clients); Files = @($files); Online = @([regex]::Matches($online, '"name":"(\w+)"') | ForEach-Object { $_.Groups[1].Value }) }
}
$now = PlayerNow
if ($Before) {
    [IO.File]::WriteAllText($ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Before), ($now | ConvertTo-Json -Depth 4))
    "$($now.Clients.Count) clients of the player, $($now.Files.Count) files, in the world: $($now.Online -join ', ')"
    return
}
$then = Get-Content -LiteralPath $After -Raw | ConvertFrom-Json
if (!@($then.Clients).Count) { 'Nothing to say: the player had no client open before the round.'; return }
$changed = @(PlayerDifferences $then $now)
if ($changed.Count) { $changed } else { 'The client of the player is as it was.' }
