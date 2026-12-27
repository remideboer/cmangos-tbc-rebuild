# What world.log says about a setting after the last start: on, off, or unknown for a world from before that line.
function SettingState([string[]] $log, [string] $name) {
    $state = 'unknown'
    foreach ($line in $log) {
        if ($line -match 'Build: [0-9a-f]{7,40}\b') { $state = 'unknown' }
        elseif ($line -match "Setting: $([regex]::Escape($name)) is (on|off)") { $state = $Matches[1] }
    }
    $state
}
