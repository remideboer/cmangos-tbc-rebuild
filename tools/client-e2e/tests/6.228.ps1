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
        $heals = @(Lines 'log' 'SPELL_HEAL;spell=Vampiric Embrace', 'to=Embracer')
        $mana = @(Lines 'rage'); $healed = 0; $given = 0; $fits = 0
        foreach ($tick in $ticks) {
            $near = @($heals | Where-Object { [math]::Abs($_.At - $tick.At) -le 0.5 })
            # 15 percent of the damage. Two ticks can fall together.
            if ($near.Count) { $healed++; if (@($near | Where-Object { [math]::Abs($_.F.amount - 0.15 * $tick.F.amount) -le 2 }).Count) { $fits++ } }
            for ($i = 1; $i -lt $mana.Count; $i++) { if ([math]::Abs($mana[$i].At - $tick.At) -le 0.5 -and $mana[$i].F.now -gt $mana[$i - 1].F.now) { $given++; break } }
        }
        $enough = $ticks.Count -ge 3
        Check 'Every tick heals the priest' $(if ($enough) { $healed -eq $ticks.Count }) "$healed of $($ticks.Count)"
        Check 'for 15 percent of the damage' $(if ($enough -and $healed) { $fits -eq $healed }) (($heals | ForEach-Object { $_.F.amount }) -join ', ')
        Check 'and gives mana' $(if ($enough) { $given -ge $ticks.Count - 1 }) "$given of $($ticks.Count)"
    }
}
