# 6.186 A mount after a cast of 3 seconds is twice as fast, and /dismount ends it. 6.184: Sprint leaves Stealth, Sinister Strike ends it.
# In the fight the mount refuses.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester13'; Character = 'Skulker'; NeedsCommit = '260a714d'
    Place = @{ map = 1; x = -3693.1; y = -4506; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 170
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/use Swift Palomino'; F3 = '/dismount'; F9 = '/targetenemy' }
    Watch = @{ auras = $true; position = $true; cast = $true; log = $true; combat = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        # A step aside and back, so that the rogue goes on looking at the dummies.
        @{ Keys = @('Q:1000'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F2'); Every = 6000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Swift Palomino'; seconds = 20 } }
        @{ Keys = @('E:600'); Every = 60000; Observe = @{ name = 'ride'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'down'; cond = 'faded'; who = 'player'; spell = 'Swift Palomino'; seconds = 10 } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'hide'; cond = 'buff'; who = 'player'; spell = 'Stealth'; seconds = 15; setup = 'no Stealth' } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'sprint'; cond = 'buff'; who = 'player'; spell = 'Sprint'; seconds = 10; setup = 'no Sprint' } }
        @{ Keys = @(); Observe = @{ name = 'hold'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 15; clear = 'F9'; setup = 'no dummy in front' } }
        @{ Keys = @('W:100'); Every = 900; Observe = @{ name = 'close'; cond = 'reach'; range = 4; seconds = 25; setup = 'could not reach the dummy' } }
        @{ Keys = @('4'); Every = 1300; Observe = @{ name = 'strike'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Sinister Strike'; by = 'by=Skulker'; seconds = 15; setup = 'no Sinister Strike' } }
        @{ Keys = @(); Observe = @{ name = 'seen'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'refused'; cond = 'error'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'The horse itself; see the pictures', 'Stealth and a potion, or talking to somebody', 'That the rogue cannot strike from the horse'
    Judge = {
        $wide = 5250; $high = 3500 # yards, WorldMapArea.dbc Dustwallow
        $walk = Step 'walk'; $mount = Step 'mount'; $ride = Step 'ride'; $down = Step 'down'
        $slow = if ($walk) { PeakSpeed ($walk.From - 0.2) ($walk.To + 0.2) $wide $high }
        $fast = if ($ride) { PeakSpeed ($ride.From - 0.2) ($ride.To + 0.2) $wide $high }
        Check 'The Swift Palomino comes' $(if ($mount) { $mount.Met }) $(if ($mount.Met) { 'yes' } else { 'no' })
        $on = First @(Spans 'buffs' 'Swift Palomino')
        $began = if ($on) { Last @(Lines 'cast' 'start;' | Where-Object At -lt $on.From) }
        if ($mount -and $mount.Met) {
            Check 'after 3 seconds' $(if ($began) { [math]::Abs($on.From - $began.At - 3) -le 0.5 }) $(if ($began) { '{0:0.0} s' -f ($on.From - $began.At) } else { 'no cast bar seen' })
            # A bonus counts from running, 7 yards a second. On foot the character goes 7 or calmly 4.75.
            Check 'It is twice as fast as running' $(if ($slow -gt 4 -and $fast -gt 4) { $fast / 7 -ge 1.8 -and $fast / 7 -le 2.2 }) ('{0:0.0} and {1:0.0} yards a second' -f $slow, $fast)
            Check '/dismount ends it' $(if ($down) { $down.Met }) $(if ($down.Met) { 'yes' } else { 'no' })
        }
        $sprint = Step 'sprint'; $strike = First (Lines 'log' 'SPELL_', 'spell=Sinister Strike', 'by=Skulker')
        $hidden = First @(Spans 'buffs' 'Stealth')
        $hold = Step 'hold'
        Check 'Sprint leaves Stealth' $(if ($hold) { !$hidden.To -or $hidden.To -gt $hold.To }) $(if ($hidden.To -and $sprint) { 'gone {0:0.0} s after Sprint' -f ($hidden.To - $sprint.To) } else { 'it stays' })
        Check 'Sinister Strike ends it' $(if ($strike -and $hidden.To -and $hidden.To -lt $strike.At - 0.7) { $null } elseif ($strike -and $hidden.To) { $hidden.To - $strike.At -le 0.7 } elseif ($strike -and $finished.At - $strike.At -gt 1) { $false }) $(if ($strike -and $hidden.To) { '{0:0.0} s after it' -f ($hidden.To - $strike.At) } else { 'it stays' })
        $no = Step 'refused'
        $fight = if ($no) { Held 'combat' $no.From }
        $rides = @(Spans 'buffs' 'Swift Palomino' | Where-Object { $no -and $_.From -gt $no.From })
        Check 'No mount in the fight' $(if (!$fight -or $fight.F.on -ne 1) { $null } elseif ($rides.Count) { $false } elseif ($no.Met) { $true } else { $false }) $(if ($no) { "$((Last @(Lines 'error' | Where-Object At -ge $no.From)).Text)" })
    }
}
