# Turns a test definition into the Lua plan of the observer add-on.
param([Parameter(Mandatory)] [string] $Test, [Parameter(Mandatory)] [string] $RunId)
$ErrorActionPreference = 'Stop'
$definition = & (Join-Path $PSScriptRoot "tests\$Test.ps1")
function Lua($value) {
    if ($value -is [bool]) { return "$value".ToLower() }
    if ($value -is [string]) { return '"' + ($value -replace '\\', '\\' -replace '"', '\"' -replace "`n", '\n') + '"' }
    if ($value -is [Collections.IDictionary]) {
        return '{ ' + (($value.Keys | Sort-Object | ForEach-Object { if ($_ -match '^[a-z]\w*$') { "$_ = $(Lua $value[$_])" } else { "[$(Lua ([string] $_))] = $(Lua $value[$_])" } }) -join ', ') + ' }'
    }
    if ($value -is [array]) { return '{ ' + (($value | ForEach-Object { Lua $_ }) -join ', ') + ' }' }
    return [Convert]::ToString($value, [cultureinfo]::InvariantCulture)
}
# Always recorded, never judged by itself: when a fight ends.
$definition.Watch.combat = $true
# A step that waits for a line of the chat or the combat log needs that log; 6.90 forgot it in round eleven.
foreach ($step in $definition.Steps) { if ($step.Observe.cond -in 'chat', 'log', 'talk') { $definition.Watch[$step.Observe.cond] = $true } }
# The same for the windows of an NPC; the chat then tells why there is none.
if (@($definition.Steps | Where-Object { $_.Observe.cond -in 'window', 'nowindow', 'entry' }).Count) { $definition.Watch.windows = $true; $definition.Watch.chat = $true }
$plan = [ordered]@{ run = $RunId; character = $definition.Character; seconds = $definition.Seconds
    helpers = $(if ($definition.Helpers) { $definition.Helpers } else { @{} }); watch = $definition.Watch }
if ($definition.Spell) { $plan.spell = $definition.Spell }
$steps = $definition.Steps | ForEach-Object { "        $(Lua $_.Observe)," }
(@('ClientE2EPlan = {') + @($plan.Keys | ForEach-Object { "    $_ = $(Lua $plan[$_])," }) + '    steps = {' + $steps + '    },' + '}') -join "`n"
