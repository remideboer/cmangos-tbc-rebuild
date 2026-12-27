# 6.347 Vial of the Sunwell saves up a little of every heal, and its use lets all of it go.
@{
    Account = 'tester16'; Character = 'Trancer'; NeedsCommit = '6f19d4cb'
    Seconds = 100
    Patience = 30
    Helpers = @{ F9 = '/target player'; F5 = '/use Vial of the Sunwell' }
    Watch = @{ log = $true; cast = $true; own = $true; auras = $true; charges = @('Holy Energy') }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = 'Trancer'; seconds = 30; setup = 'nobody selected' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'save'; cond = 'stacks'; spell = 'Holy Energy'; count = 4; seconds = 30 } }
        @{ Keys = @('F5'); Every = 2000; Observe = @{ name = 'use'; cond = 'faded'; who = 'player'; spell = 'Holy Energy'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The health bar: the priest is whole'
    Judge = {
        $save = Step 'save'; $use = Step 'use'
        if (!$save) { return }
        Check 'Every heal saves up Holy Energy' $save.Met "charges $(@(Lines 'charges1' | ForEach-Object { $_.F.now }) -join ', ')"
        if ($use) {
            Check 'The use lets it go' $use.Met "charges $((Held 'charges1' $use.To).F.now)"
            $most = Last @(Lines 'charges1' | Where-Object { $_.At -lt $use.To -and [int] $_.F.now -gt 0 })
            $heal = First @(Lines 'log' 'SPELL_HEAL', 'to=Trancer' | Where-Object { $_.At -ge $use.From -and $_.Text -notmatch 'spell=(Renew|Flash Heal)' })
            if ($use.Met) { Check 'and heals 100 for each' ($heal -and [int] $heal.F.amount -eq 100 * [int] $most.F.now) $(if ($heal) { "$($most.F.now) charges, $($heal.Text)" } else { 'no heal' }) }
        }
    }
}
