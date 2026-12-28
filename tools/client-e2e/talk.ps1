# A conversation with an NPC. A test cannot click in the world, so the test server opens the window (docs/features/tester-talk.md);
# from there on it is the client itself: its window, its buttons, its packets. F11 selects the NPC and F12 says .tester talk.

$ClickNotTested = 'The right click on the NPC: .tester talk sent the packet of that click'

# The helper keys of a test: those two, and what the test presses in the windows itself.
function TalkKeys([string] $npc, [hashtable] $more = @{}) { @{ F11 = "/target $npc"; F12 = '/say .tester talk' } + $more }
# The steps until this window is open. The number tells a second conversation apart.
# $then: a key for a conversation in between. The client skips one with a single choice by itself, so nobody can wait for it.
function TalkTo([string] $npc, [string] $window, [string] $number = '', [string[]] $then = @()) {
    @{ Keys = @('F11'); Every = 1500; Observe = @{ name = "npc$number"; cond = 'unit'; who = 'target'; unit = $npc; seconds = 20; setup = "$npc is not there" } }
    @{ Keys = @('F12') + $then; Every = 2500; Observe = @{ name = "talk$number"; cond = 'window'; window = $window; seconds = 20; setup = "no window '$window' of $npc" } }
}
# One press, and then so many seconds to see what comes of it.
function PressOnce([string] $key, [string] $name, [int] $wait = 3) { @{ Keys = @($key); Every = 60000; Observe = @{ name = $name; cond = 'wait'; wait = $wait; seconds = $wait + 5 } } }
function LookFor([string] $name, [int] $wait = 2) { @{ Keys = @(); Observe = @{ name = $name; cond = 'wait'; wait = $wait; seconds = $wait + 5 } } }

# For the judge: the lines of a window at a moment.
function Rows([string] $window, [double] $at) {
    $now = [ordered]@{}
    foreach ($line in $lines) {
        if ($line.At -gt $at) { break }
        if ($line.Kind -eq 'windowgone' -and $line.F.name -eq $window) { $now.Clear() }
        elseif ($line.Kind -eq 'entry' -and $line.F.window -eq $window) { $now[$line.Text] = [pscustomobject] $line.F }
        elseif ($line.Kind -eq 'entrygone' -and $line.F.window -eq $window) { $now.Remove($line.Text) }
    }
    @($now.Values)
}
function Row([string] $window, [double] $at, [string] $name, [string] $rank = '*') {
    First @(Rows $window $at | Where-Object { $_.name -eq $name -and ($rank -eq '*' -or $_.rank -eq $rank) })
}
# The names in those lines. The server puts the level before the title of a quest, and the lab database says which.
function Titles([object[]] $rows) { @($rows | ForEach-Object { $_.name -replace '^\[\d+\] ', '' }) }
# What a window said at a moment, or nothing when it was not open.
function TextOf([string] $window, [double] $at) {
    $last = Last @($lines | Where-Object { $_.At -le $at -and $_.Kind -in 'window', 'windowgone' -and $_.F.name -eq $window })
    if ($last -and $last.Kind -eq 'window') { $last.F.text }
}
# Whether a helper key really pressed something, and otherwise why not.
function Pressed([string] $what) { @(Lines 'pressed' "what=$what;" | Where-Object { $_.F.done -eq 1 }).Count -gt 0 }
function WhyNot([string] $what) {
    if (Pressed $what) { return 'pressed' }
    $line = Last @(Lines 'pressed' "what=$what;")
    if ($line) { "the button was $($line.F.why)" } else { 'no key was pressed' }
}
# Copper that went away between two moments, and experience.
function Paid([double] $from, [double] $to) { (Held 'money' $from).F.copper - (Held 'money' $to).F.copper }
function XpSpent([double] $from, [double] $to) { (Held 'xp' $from).F.now - (Held 'xp' $to).F.now }
# For a test after a new login: whether the record before it learned this.
function NotLearnedBefore([string] $who, [string] $what, [string] $test) {
    $before = First (Lines 'previous')
    if (!$before -or $before.F.character -ne $who -or $before.F.learned -ne $what) { "the record before this one did not learn ${what}: run $test first" }
}
