# 6.99 Aimed, Steady and Arcane Shot count the damage of the bow, and every shot takes an arrow.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Marksman'; NeedsCommit = '17b30f47'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; cast = $true; ranged = $true; ammo = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # Most shots are critical, because the dummy is so far below level 70. Once per cast; 6.116 is about pressing again.
        @{ Keys = @('1'); Every = 4500; Observe = @{ name = 'aimed'; cond = 'log'; kind = '_DAMAGE'; spell = 'spell=Aimed Shot'; by = 'by=Marksman'; seconds = 60; setup = 'Aimed Shot did not land' } }
        @{ Keys = @('2'); Every = 3200; Observe = @{ name = 'steady'; cond = 'log'; kind = '_DAMAGE'; spell = 'spell=Steady Shot'; by = 'by=Marksman'; seconds = 30; setup = 'Steady Shot did not land' } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'arcane'; cond = 'log'; kind = '_DAMAGE'; spell = 'spell=Arcane Shot'; by = 'by=Marksman'; seconds = 30; setup = 'Arcane Shot did not land' } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 3 } }
    )
    NotProven = 'The arrow in the air', 'Damage against an enemy with armor'
    Problem = {
        $other = First @(Lines 'ammo' | Where-Object { $_.F.item -ne 28056 })
        if ($other) { "other arrows in the ammo slot: item $($other.F.item)" }
    }
    Judge = {
        $sheet = Last (Lines 'ranged')
        Check 'The character window shows 332 to 477' $(if ($sheet) { [math]::Abs($sheet.F.low - 332) -le 5 -and [math]::Abs($sheet.F.high - 477) -le 5 }) "$($sheet.F.low) to $($sheet.F.high)"
        foreach ($shot in @('Aimed Shot', 1150, 1400), @('Steady Shot', 375, 525), @('Arcane Shot', 300, 340)) {
            $hits = @(Lines 'log' "spell=$($shot[0])", 'by=Marksman' | Where-Object { $_.Text -match '^(RANGE|SPELL)_DAMAGE' } | ForEach-Object { if ($_.F.crit -eq 1) { [math]::Round($_.F.amount / 2) } else { $_.F.amount } }) # a critical shot does twice the damage
            Check "$($shot[0]) does $($shot[1]) to $($shot[2])" $(if ($hits.Count) { !@($hits | Where-Object { $_ -lt $shot[1] -or $_ -gt $shot[2] }).Count }) ($hits -join ', ')
        }
        # A miss takes an arrow too. One can be in the air at the end.
        $shots = @(Lines 'log' 'by=Marksman' | Where-Object { $_.Text -match '^(RANGE|SPELL)_(DAMAGE|MISSED)' -and $_.F.spell -like '* Shot' }).Count
        $ammo = @(Lines 'ammo' 'count='); $used = if ($ammo.Count) { $ammo[0].F.count - $ammo[-1].F.count }
        Check 'Every shot takes one arrow' $(if ($ammo.Count) { $used -ge $shots -and $used -le $shots + 1 }) "$used arrows, $shots shots"
    }
}
