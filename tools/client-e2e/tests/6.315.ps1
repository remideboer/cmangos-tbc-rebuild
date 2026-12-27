# 6.315 Rupture lasts longer and does more with more combo points; Envenom lights up with Deadly Poison on the enemy and uses it up.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Shiv'; NeedsCommit = 'c753a0bd'
    Seconds = 220
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    # Slot 17 is the off hand; the poison takes 3 seconds. Only a hand with a poison on it asks before it takes another one.
    # F8 comes third: a second F6 would leave the client waiting for an item, and then it selects nobody.
    Helpers = @{ F9 = '/targetenemy'; F8 = '/stopattack'; F6 = '/use Deadly Poison VII'; F5 = "/use 17`n/run if StaticPopup1:IsShown() then StaticPopup1Button1:Click() end" }
    Watch = @{ log = $true; periodic = $true; cast = $true; combo = $true; marks = $true; markStacks = 'Deadly Poison VII'; button = 10; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F6', 'F5', 'F8', 'F8'); Every = 4000; Observe = @{ name = 'poison'; cond = 'wait'; wait = 9; seconds = 12 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 3; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('3'); Every = 1300; Observe = @{ name = 'one'; cond = 'combo'; count = 1; seconds = 15; setup = 'no combo point' } }
        @{ Keys = @('9'); Every = 1300; Observe = @{ name = 'short'; cond = 'debuff'; who = 'target'; spell = 'Rupture'; seconds = 12 } }
        @{ Keys = @('F8'); Every = 60000; Observe = @{ name = 'short over'; cond = 'clean'; who = 'target'; spell = 'Rupture'; seconds = 22 } }
        @{ Keys = @('3'); Every = 1300; Observe = @{ name = 'five'; cond = 'combo'; count = 5; seconds = 40; setup = 'no five combo points' } }
        @{ Keys = @('9'); Every = 1300; Observe = @{ name = 'long'; cond = 'debuff'; who = 'target'; spell = 'Rupture'; seconds = 12 } }
        @{ Keys = @('F8'); Every = 60000; Observe = @{ name = 'long over'; cond = 'clean'; who = 'target'; spell = 'Rupture'; seconds = 22 } }
        # Shiv always applies the poison of the off hand.
        @{ Keys = @('2'); Every = 1300; Observe = @{ name = 'doses'; cond = 'combo'; count = 5; seconds = 40; setup = 'no five combo points with Shiv' } }
        @{ Keys = @('0'); Every = 1300; Observe = @{ name = 'envenom'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Envenom'; by = 'by=Shiv'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 0.8; seconds = 3 } }
    )
    NotProven = 'Three and four points', 'What the attack power adds'
    Problem = {
        $doses = Step 'doses'
        if ($doses -and $doses.Met -and (Held 'marks' $doses.To).F.names -notmatch 'Deadly Poison') { 'no Deadly Poison on the dummy: is it on the off hand?' }
    }
    Judge = {
        $spans = @(Spans 'marks' 'Rupture'); $over = Step 'short over'; $done = Step 'long over'
        $told = ($spans | ForEach-Object { if ($_.To) { '{0:0.0} s' -f ($_.To - $_.From) } else { 'open' } }) -join ', '
        # The points of the moment just before.
        $points = @($spans | ForEach-Object { (Held 'combo' ($_.From - 0.4)).F.count })
        $a = if ($spans.Count -ge 1 -and $spans[0].To) { $spans[0].To - $spans[0].From }
        $b = if ($spans.Count -ge 2 -and $spans[1].To) { $spans[1].To - $spans[1].From }
        Check 'Rupture with one point lasts 8 seconds' $(if ($a) { if ($points[0] -eq 1) { [math]::Abs($a - 8) -le 0.8 } } elseif ($over -and !$over.Met) { $false }) $told
        Check 'and with five 16' $(if ($b) { if ($points[1] -eq 5) { [math]::Abs($b - 16) -le 0.8 } } elseif ($done -and !$done.Met) { $false }) $told
        if ($spans.Count -ge 2) {
            $ticks = @(Lines 'log' 'SPELL_PERIODIC_DAMAGE;spell=Rupture', 'by=Shiv')
            $few = First @($ticks | Where-Object { $_.At -lt $spans[1].From }); $many = First @($ticks | Where-Object { $_.At -gt $spans[1].From })
            Check 'Each tick does more with five' $(if ($few -and $many) { $many.F.amount -gt $few.F.amount }) "$($few.F.amount) and $($many.F.amount)"
        }
        $try = Step 'envenom'
        if (!$try) { return }
        $hit = First (Lines 'log' 'SPELL_DAMAGE;spell=Envenom', 'by=Shiv')
        $until = if ($hit) { $hit.At - 0.3 } else { $try.To }
        $poison = (Held 'marks' $until).F.names -match 'Deadly Poison'
        Check 'Envenom lights up with the poison' $(if ($poison) { [bool] @(Lines 'button' 'lit=1' | Where-Object At -le $until).Count }) "$((Held 'marks' $until).F.names)"
        Check 'and lands' $(if ($hit) { $true } elseif ($poison) { $false }) "$($hit.F.amount)"
        if ($hit -and (Step 'end')) {
            # The next blow can bring a new dose, so any moment without the poison counts.
            $after = @(Lines 'marks' | Where-Object { $_.At -ge $hit.At - 0.2 -and $_.At -le $hit.At + 0.8 })
            Check 'It uses the doses up' ([bool] @($after | Where-Object { $_.F.names -notmatch 'Deadly Poison' }).Count) $(if ($after.Count) { ($after | ForEach-Object { $_.F.names }) -join ' | ' } else { 'the poison stays' })
        }
    }
}
