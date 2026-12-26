# 6.214 The icon of Lightning Shield counts down from 3. 6.215: Earth Shield heals at most once in 3 seconds and counts down from 6.
$enemy = 'Razormane Defender'
@{
    Account = 'tester10'; Character = 'Stormshield'; NeedsCommit = '35d96bd4'
    Seconds = 210
    Patience = 5 # the Defender fights on: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/cast Lightning Bolt(Rank 1)'; F5 = '/cast [target=player] Earth Shield' }
    Watch = @{ log = $true; auras = $true; cast = $true; own = $true; charges = @('Lightning Shield', 'Earth Shield'); enemy = $enemy }
    Steps = @(
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Lightning Shield'; seconds = 20; setup = 'no Lightning Shield' } }
        @{ Keys = @('F9', 'F8'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Lightning Bolt'; by = 'by=Stormshield'; seconds = 40; setup = 'Lightning Bolt did not reach the Defender' } }
        @{ Keys = @(); Observe = @{ name = 'spent'; cond = 'faded'; who = 'player'; spell = 'Lightning Shield'; seconds = 60 } }
        @{ Keys = @('F5'); Every = 1700; Observe = @{ name = 'earth'; cond = 'buff'; who = 'player'; spell = 'Earth Shield'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'heal'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'spell=Earth Shield'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'more'; cond = 'wait'; wait = 12; seconds = 14 } }
    )
    NotProven = 'The number after a new login', 'Earth Shield on somebody else'
    Problem = {
        if ($timeouts -contains 'earth' -and @(Lines 'error' 'mana').Count) { 'not enough mana for Earth Shield' } else { OtherAttacker 'Razormane Defender' }
    }
    Judge = {
        $numbers = { param($kind) @(Lines $kind | ForEach-Object { $_.F.now } | Where-Object { $_ -gt 0 }) }
        $light = & $numbers 'charges1'
        Check '6.214 The icon begins at 3' $(if ($light.Count) { $light[0] -eq 3 }) ($light -join ', ')
        $spent = Step 'spent'
        Check '6.214 and counts 3, 2, 1' $(if ($spent.Met) { ($light -join ' ') -eq '3 2 1' }) ($light -join ', ')
        $drops = @(Lines 'charges1' | Where-Object { $_.F.now -lt 3 -and $light.Count -and $_.At -gt (First @(Lines 'charges1' 'now=3')).At })
        $answers = @(Lines 'log' 'spell=Lightning Shield', 'by=Stormshield' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $loose = @($drops | Where-Object { $d = $_; !@($answers | Where-Object { [math]::Abs($_.At - $d.At) -le 1 }).Count })
        Check '6.214 with every bolt' $(if ($drops.Count -and $answers.Count) { !$loose.Count }) "$($answers.Count) bolts, $($drops.Count) times less"
        $earth = Step 'earth'
        if (!$earth) { return }
        Check '6.215 Earth Shield is on the shaman' $earth.Met "$($earth.Met)"
        if (!$earth.Met) { return }
        $six = & $numbers 'charges2'
        Check '6.215 The icon begins at 6' $(if ($six.Count) { $six[0] -eq 6 }) ($six -join ', ')
        $heals = @(Lines 'log' 'SPELL_HEAL', 'spell=Earth Shield', 'to=Stormshield')
        $blows = @(Lines 'log' 'SWING_DAMAGE', 'by=Razormane Defender' | Where-Object { $_.At -gt $earth.To })
        Check '6.215 It heals when a blow lands' $(if ($heals.Count) { $true } elseif ($blows.Count) { $false }) (($heals | ForEach-Object { $_.F.amount }) -join ', ')
        $gaps = @(for ($i = 1; $i -lt $heals.Count; $i++) { $heals[$i].At - $heals[$i - 1].At })
        Check '6.215 At most once in 3 seconds' $(if ($gaps.Count) { ($gaps | Measure-Object -Minimum).Minimum -ge 2.7 }) (($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')
        # The last heal can be there before the icon.
        Check '6.215 One less with every heal' $(if ($heals.Count -ge 2 -and $six.Count) { [math]::Abs((6 - $six[-1]) - $heals.Count) -le 1 -and ($six -join ' ') -eq ((6..$six[-1]) -join ' ') }) "$($six -join ', ') for $($heals.Count) heals"
    }
}
