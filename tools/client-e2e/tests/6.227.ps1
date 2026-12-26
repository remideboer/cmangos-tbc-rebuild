# 6.227 Combustion: grows with every fire spell that lands and ends after three critical ones; a critical one burns on (Ignite) and gives mana back.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester15'; Character = 'Igniter'; NeedsCommit = '0cd5583a'
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; periodic = $true; charges = @('Combustion'); marks = $true; auras = $true; rage = $true; cast = $true; enemy = $enemy; cooldowns = @(2) }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'combustion'; cond = 'buff'; who = 'player'; spell = 'Combustion'; seconds = 12; setup = 'no Combustion' } }
        # Ten percent more chance with every hit, so three critical ones come within some fifteen casts.
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'over'; cond = 'faded'; who = 'player'; spell = 'Combustion'; seconds = 60 } }
        @{ Keys = @(); Observe = @{ name = 'burns'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'How much the chance grows with every hit', 'The size of Ignite'
    Judge = {
        $over = Step 'over'; $burns = Step 'burns'; $start = Step 'combustion'
        if (!$over) { return }
        $counts = @(Lines 'charges1' | Where-Object { $_.At -gt $start.From -and $_.At -le $over.To } | ForEach-Object { [int] $_.F.now })
        $most = ($counts | Measure-Object -Maximum).Maximum
        $all = @(Lines 'log' 'SPELL_DAMAGE;spell=Scorch', 'by=Igniter' | Where-Object { $_.At -ge $start.To -and $_.At -le $over.To + 0.3 })
        $crits = @($all | Where-Object { $_.F.crit })
        Check 'Combustion grows with every hit' $(if ($all.Count -ge 3) { $most -ge 2 }) "to $most with $($all.Count) hits"
        Check 'and ends after three critical ones' $(if ($over.Met) { $crits.Count -eq 3 } elseif ($crits.Count -ge 3) { $false }) "$($crits.Count) critical of $($all.Count)"
        if (!$over.Met -or !$burns) { return }
        $early = (Held 'cooldown2' ($over.To - 0.5)).F.tenths; $late = (Held 'cooldown2' $burns.To).F.tenths
        Check 'Only then its cooldown begins' ($early -eq 0 -and $late -gt 0) "$early, then $late tenths"
        if (!$crits.Count) { return }
        $ticks = @(Lines 'log' 'SPELL_PERIODIC_DAMAGE;spell=Ignite', 'by=Igniter')
        Check 'A critical one burns on' ($ticks.Count -ge 2) "$($ticks.Count) ticks: $(($ticks | ForEach-Object { $_.F.amount }) -join ', ')"
        # The mana goes up at the moment of the critical hit; within five seconds of a cast nothing else gives it.
        $mana = @(Lines 'rage'); $back = 0
        foreach ($crit in $crits) {
            for ($i = 1; $i -lt $mana.Count; $i++) { if ([math]::Abs($mana[$i].At - $crit.At) -le 0.5 -and $mana[$i].F.now -ge $mana[$i - 1].F.now + 15) { $back++; break } }
        }
        Check 'and gives mana back' ($back -eq $crits.Count) "$back of $($crits.Count) times"
    }
}
