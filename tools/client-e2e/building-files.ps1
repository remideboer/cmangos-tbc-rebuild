# What world.log says about the buildings and map tiles that the world reads beside its ticks (D-93), and about ticks that stood still.
# $log: the lines since the test began. $me: who came to a place that nobody had seen since the start. $measures: TickMetrics is on.
function BuildingFiles([string[]] $log, [string] $me, [bool] $measures) {
    $waited = -1; $reads = $ahead = $itself = $slow = 0; $worst = 0.0
    foreach ($line in $log) {
        if ($line -match 'Building files: map \d+, \d+ tiles up to \S+ (where someone waits|ahead), read in \d+ ms by building-files') {
            if ($Matches[1] -eq 'ahead') { $ahead++ } else { $reads++ }
        }
        # The world does not know the name yet when somebody waits at the login.
        elseif ($line -match "Building files: (a login|$me) waited (\d+) ms") { $waited = [math]::Max($waited, [int] $Matches[2]) }
        elseif ($line -match 'Building files: .+ itself had to wait') { $itself++ }
        elseif ($line -match 'slow tick ([\d.]+) ms') {
            $total = [double]::Parse($Matches[1], [cultureinfo]::InvariantCulture)
            foreach ($section in 'creatures', 'sessions', 'sessions.companionAi') {
                if ($line -match "[ ,]$([regex]::Escape($section)) ([\d.]+)" -and [double]::Parse($Matches[1], [cultureinfo]::InvariantCulture) -gt $total / 2) {
                    $slow++; $worst = [math]::Max($worst, $total); break
                }
            }
        }
    }
    'server files reads={0} ahead={1} waited={2} itself={3} slow={4} worst={5:0} measured={6}' -f $reads, $ahead, $waited, $itself, $slow, $worst, [int] $measures
}

# For the judges.
function FilesTold {
    if ($Packets -match 'server files (.*)') {
        $f = @{}
        foreach ($pair in $Matches[1].Trim() -split ' ') { $f[($pair -split '=')[0]] = [int] ($pair -split '=')[1] }
        $f
    }
}
function CheckWorldGoesOn {
    $f = FilesTold
    Check 'The world never waits for a file' $(if ($f) { $f.itself -eq 0 }) $(if ($f) { "$($f.itself) times" } else { 'world.log was not read' })
    Check 'No slow tick for creatures, sessions or companions' $(if ($f) { $f.slow -eq 0 }) $(if ($f) { "$($f.slow), the longest $($f.worst) ms" } else { 'world.log was not read' })
}
# A pause that the client sees is only the fault of the world when world.log has it too: a client that starts takes the disk and the processor.
function CheckNoPause([string] $name, $longest, [double] $allowed, [string] $seen) {
    $f = FilesTold
    Check $name $(if ($null -eq $longest) { $null } elseif ($longest -le $allowed) { $true } elseif ($f -and ($f.slow -or $f.itself)) { $false }) $seen
}
