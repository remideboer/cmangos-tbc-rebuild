# 6.306 Sunder Armor can miss or be dodged or parried: no stack then, and most of the rage comes back.
# Row 6.364: on this slope the ravager comes so close that Sunder Armor is never out of range.
# Not on a dummy: those are of level 1, and nobody of a high level misses them.
$enemy = 'Quillfang Ravager'
@{
    Account = 'tester16'; Character = 'Sunderer'; NeedsCommit = 'a4fecdb1'
    Seconds = 330
    Patience = 5 # the ravager can still live: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/cast Sunder Armor'; F5 = '/cast Bloodrage'; F4 = '/use Mighty Rage Potion' }
    Watch = @{ log = $true; cast = $true; rage = $true; own = $true; markStacks = 'Sunder Armor'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 30; clear = 'F9'; setup = 'no ravager' } }
        # Strike first: the ravager can already be there, and a step then ends behind its back.
        @{ Keys = @('F7', 'W:400'); Every = 700; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Sunderer'; seconds = 40; setup = 'no blow on the ravager' } }
        # The walk can end behind the ravager. A step back brings it in front again: it follows.
        @{ Keys = @('F6', 'F8', 'F5', 'F4', 'S:300'); Every = 700; Observe = @{ name = 'front'; cond = 'cast'; spell = 'Sunder Armor'; seconds = 45; setup = 'the ravager stays behind the warrior, or there is no rage' } }
        # Without own blows the ravager lives longer. The rage comes from its bites and from Bloodrage.
        @{ Keys = @('F6', 'F8', 'F6', 'F5', 'F8', 'F4'); Every = 700; Observe = @{ name = 'avoided'; cond = 'log'; kind = 'SPELL_MISSED'; spell = 'spell=Sunder Armor'; by = 'by=Sunderer'; seconds = 140 } }
        # Sunder Armor also starts an own blow, whose rage hides what comes back: more than one time is needed.
        @{ Keys = @('F6', 'F8', 'F8'); Every = 700; Observe = @{ name = 'again'; cond = 'wait'; wait = 60; seconds = 62 } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'end'; cond = 'wait'; wait = 1.5; seconds = 3 } }
    )
    NotProven = 'How often it happens'
    Judge = {
        $try = Step 'avoided'
        $miss = First (Lines 'log' 'SPELL_MISSED;spell=Sunder Armor', 'by=Sunderer')
        $casts = @(Lines 'cast' 'succeeded;spell=Sunder Armor').Count
        # One in ten is avoided: 30 without one happen in 4 of a hundred tests.
        Check 'Sunder Armor is avoided now and then' $(if ($miss) { $true } elseif ($try -and !$try.Met -and $casts -ge 30) { $false }) $(if ($miss) { "$($miss.F.how) after $casts casts" } else { "never in $casts casts" })
        if ($try) {
            $far = @(Lines 'error' 'Out of range' | Where-Object { $_.At -gt $try.From + 1 -and $_.At -le $try.To }).Count
            Check '6.364 It is never out of range on the slope' $(if ($far) { $false } elseif ($casts) { $true }) "$far times, $casts casts"
        }
        if ($miss) {
            $before = Held 'markstacks' ($miss.At - 0.4); $after = Held 'markstacks' ($miss.At + 0.6)
            # The ravager cannot have more than five anyway.
            if ($before.F.now -lt 5) { Check 'No stack comes with it' ($after.F.now -le $before.F.now) "$($before.F.now) to $($after.F.now)" }
            # It costs 15; four fifths come back. A blow of the ravager gives 2 at most, an own blow more.
            $calm = First @(Lines 'log' 'SPELL_MISSED;spell=Sunder Armor', 'by=Sunderer' | Where-Object { $at = $_.At; !@(Lines 'log' 'SWING_', 'by=Sunderer' | Where-Object { [math]::Abs($_.At - $at) -le 0.8 }).Count })
            if ($calm) { $miss = $calm }
            $had = Held 'rage' ($miss.At - 0.5); $left = Held 'rage' ($miss.At + 0.6)
            $swing = @(Lines 'log' 'SWING_', 'by=Sunderer' | Where-Object { [math]::Abs($_.At - $miss.At) -le 0.8 }).Count
            # Mostly an own blow falls together with it. A Sunder Armor that lands, with such a blow, shows what that is worth.
            $near = { param($lines, $at) @($lines | Where-Object { [math]::Abs($_.At - $at) -le 0.2 }).Count }
            $blows = @(Lines 'log' 'SWING_DAMAGE', 'by=Sunderer', 'crit=0'); $misses = @(Lines 'log' 'SPELL_MISSED;spell=Sunder Armor', 'by=Sunderer')
            $change = { param($at) $from = Held 'rage' ($at - 0.5); $to = Held 'rage' ($at + 0.6); if ($from -and $to) { $to.F.now - $from.F.now } }
            $landed = @(Lines 'cast' 'succeeded;spell=Sunder Armor' | Where-Object { (& $near $blows $_.At) -and !(& $near $misses $_.At) } | ForEach-Object { & $change $_.At } | Sort-Object)
            $back = if ($swing -and $landed.Count -ge 3 -and (& $near $blows $miss.At)) { (& $change $miss.At) - $landed[[int][math]::Floor($landed.Count / 2)] }
            $told = "$($had.F.now) to $($left.F.now)$(if ($null -ne $back) { ", and a blow came between: $back more than when it lands" } elseif ($swing) { ', and a blow came between' })"
            Check 'Most of the rage comes back' $(if ($had -and $left) { if ($had.F.now - $left.F.now -gt 5) { $false } elseif (!$swing) { $true } elseif ($null -ne $back) { if ($back -ge 9) { $true } elseif ($back -le 5) { $false } } }) $told
        }
    }
}
