# 6.228 Shadow damage heals the priest (Vampiric Embrace) and gives mana (Vampiric Touch).
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Embracer'; NeedsCommit = '0cd5583a'
    Seconds = 150
    Patience = 5 # the tiger can fight on: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack' }
    Watch = @{ log = $true; periodic = $true; marks = $true; own = $true; rage = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F9', 'W:400'); Every = 900; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 3; seconds = 40; clear = 'F9'; setup = 'no tiger within the range of Vampiric Touch' } }
        # First the pain, so that the tiger strikes and the priest has health to win back.
        @{ Keys = @('4'); Every = 1700; Observe = @{ name = 'pain'; cond = 'debuff'; who = 'target'; spell = 'Shadow Word: Pain'; seconds = 12; setup = 'no Shadow Word: Pain on the tiger' } }
        @{ Keys = @('3'); Every = 1900; Observe = @{ name = 'touch'; cond = 'debuff'; who = 'target'; spell = 'Vampiric Touch'; seconds = 15; setup = 'no Vampiric Touch on the tiger' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'wounded'; cond = 'missing'; health = 150; seconds = 20; setup = 'the tiger did not wound the priest' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'embrace'; cond = 'debuff'; who = 'target'; spell = 'Vampiric Embrace'; seconds = 12; setup = 'no Vampiric Embrace on the tiger' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'more'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'The same for the others in a group'
    Problem = { $other = OtherAttacker 'Young Stranglethorn Tiger'; if ($other) { $other } }
    Judge = {
        $more = Step 'more'
        if (!$more) { return }
        $from = (Step 'embrace').To
        $ticks = @(Lines 'log' 'SPELL_PERIODIC_DAMAGE', 'by=Embracer' | Where-Object { $_.At -gt $from + 0.2 -and $_.At -lt $more.To - 0.5 })
        # The client writes no line about this heal, so the health itself tells it. A blow of the tiger at that moment spoils that.
        $own = @(Lines 'own'); $blows = @(Lines 'log' 'to=Embracer' | Where-Object { $_.Text -match '^(SWING|SPELL)_DAMAGE' })
        $clean = @($ticks | Where-Object { $at = $_.At; !@($blows | Where-Object { $_.At -ge $at - 0.2 -and $_.At -le $at + 0.4 }).Count })
        $gains = @(foreach ($tick in $clean) {
            $was = Held 'own' ($tick.At - 0.01); $is = First @($own | Where-Object { $_.At -ge $tick.At -and $_.At -le $tick.At + 0.4 })
            [pscustomobject]@{ Gain = $(if ($is) { $is.F.health - $was.F.health } else { 0 }); Want = 0.15 * $tick.F.amount }
        })
        $healed = @($gains | Where-Object Gain -gt 0).Count; $fits = @($gains | Where-Object { [math]::Abs($_.Gain - $_.Want) -le 2 }).Count
        $mana = @(Lines 'rage'); $given = 0
        foreach ($tick in $ticks) {
            for ($i = 1; $i -lt $mana.Count; $i++) { if ([math]::Abs($mana[$i].At - $tick.At) -le 0.5 -and $mana[$i].F.now -gt $mana[$i - 1].F.now) { $given++; break } }
        }
        $enough = $ticks.Count -ge 3
        Check 'Every tick heals the priest' $(if ($clean.Count -ge 2) { $healed -eq $clean.Count }) "$healed of $($clean.Count)"
        Check 'for 15 percent of the damage' $(if ($clean.Count -ge 2 -and $healed) { $fits -eq $healed }) (($gains | ForEach-Object { "$($_.Gain) of $($_.Want)" }) -join ', ')
        Check 'and gives mana' $(if ($enough) { $given -ge $ticks.Count - 1 }) "$given of $($ticks.Count)"
    }
}
