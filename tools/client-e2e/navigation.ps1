# What world.log says about the navigation library after the last start: loaded, missing, or unknown for a world from before 32a2c66c.
function NavigationState([string[]] $log) {
    $state = 'unknown'
    foreach ($line in $log) {
        if ($line -match 'Build: [0-9a-f]{7,40}\b') { $state = 'unknown' }
        elseif ($line -match 'Navigation: (NOT )?loaded') { $state = if ($Matches[1]) { 'missing' } else { 'loaded' } }
    }
    $state
}
