# 6.114 Lightning Shield strikes back three times and is gone. The Defender lives through it.
$enemy = 'Razormane Defender'
@{
    Account = 'tester10'; Character = 'Stormshield'; NeedsCommit = 'f558780f'
    Seconds = 190
    Patience = 5 # the Defender fights on: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/cast Lightning Bolt(Rank 1)' }
    Watch = @{ log = $true; auras = $true; combat = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Lightning Shield'; seconds = 20; setup = 'no Lightning Shield' } }
        @{ Keys = @('F9', 'F8'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Lightning Bolt'; by = 'by=Stormshield'; seconds = 40; setup = 'Lightning Bolt did not reach the Defender' } }
        @{ Keys = @(); Observe = @{ name = 'spent'; cond = 'faded'; who = 'player'; spell = 'Lightning Shield'; seconds = 60 } }
        # Two more blows.
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 6; seconds = 8 } }
    )
    NotProven = 'The globes around the character; see the pictures', 'That every blow is answered: there are 3 seconds between two answers'
    Problem = { OtherAttacker 'Razormane Defender' }
    Judge = {
        $blows = @(Lines 'log' 'SWING_DAMAGE', 'by=Razormane Defender', 'to=Stormshield')
        $answers = @(Lines 'log' 'spell=Lightning Shield', 'by=Stormshield' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $worn = Carried 'buffs' 'Lightning Shield'
        $gone = if ($worn) { $worn.To }
        $first = First $blows
        # Time enough for three answers.
        $enough = $gone -or ($first -and $finished.At - $first.At -ge 20 -and $blows.Count -ge 6)
        Check 'It strikes back three times' $(if ($answers.Count -gt 3) { $false } elseif ($enough) { $answers.Count -eq 3 }) "$($answers.Count) times ($(($answers | ForEach-Object { $_.F.amount }) -join ', ')) for $($blows.Count) blows"
        $at = @(Lines 'log' 'by=Razormane Defender', 'to=Stormshield')
        $loose = First @($answers | Where-Object { $a = $_; !@($at | Where-Object { [math]::Abs($_.At - $a.At) -le 0.6 }).Count })
        Check 'Every time with a blow of the Defender' $(if ($answers.Count) { !$loose }) $(if ($loose) { "not at $($loose.At) s" })
        $third = if ($answers.Count -ge 3) { $answers[2] }
        $later = if ($gone) { @($blows | Where-Object At -gt ($gone + 0.6)).Count }
        Check 'The buff is gone with the third' $(if ($third -and $gone) { [math]::Abs($gone - $third.At) -le 1 } elseif ($third -and $finished.At - $third.At -gt 1.5) { $false }) $(if ($gone) { "gone at $gone s, $later blows after it" } else { 'it stays' })
    }
}
