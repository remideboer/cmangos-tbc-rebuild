# What world.log says about a setting after the last start: on, off, or unknown for a world from before that line.
function SettingState([string[]] $log, [string] $name) {
    $state = 'unknown'
    foreach ($line in $log) {
        if ($line -match 'Build: [0-9a-f]{7,40}\b') { $state = 'unknown' }
        elseif ($line -match "Setting: $([regex]::Escape($name)) is (on|off)") { $state = $Matches[1] }
    }
    $state
}
# For a world that does not write a line about this setting: what the file says that it read at its start.
function SettingInFile([string[]] $conf, [datetime] $written, [datetime] $started, [string] $name) {
    $line = @($conf | Where-Object { $_ -match "^\s*$([regex]::Escape($name))\s*=" })[-1]
    if (!$line -or $written -ge $started) { return 'unknown' }
    if ($line -match '=\s*"?1"?\s*$') { 'on' } else { 'off' }
}
