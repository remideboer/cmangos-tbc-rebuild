# 6.198 Mark of the Wild gives 340 armor and 14 agility, and that agility 28 armor more.
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '676370af'
    Place = @{ map = 1; x = -3689.1; y = -4506.1; radius = 12; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 70
    Patience = 30
    Helpers = @{ F2 = '/cast [target=player] Mark of the Wild'; F3 = '/cancelaura Mark of the Wild'; F5 = '/cancelform' }
    Watch = @{ sheet = $true; auras = $true; powerType = $true; cast = $true }
    Steps = @(
        # After an earlier run the druid comes back in the last form.
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'no form'; cond = 'power'; kind = 0; seconds = 30; setup = 'the druid stays in a form' } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'plain'; cond = 'wait'; wait = 16; seconds = 19 } }
        @{ Keys = @('F2'); Every = 2500; Observe = @{ name = 'mark'; cond = 'buff'; who = 'player'; spell = 'Mark of the Wild'; seconds = 12; setup = 'no Mark of the Wild' } }
        @{ Keys = @(); Observe = @{ name = 'with'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'off'; cond = 'faded'; who = 'player'; spell = 'Mark of the Wild'; seconds = 10; setup = 'the buff could not be taken away' } }
        @{ Keys = @(); Observe = @{ name = 'without'; cond = 'wait'; wait = 2.5; seconds = 5 } }
    )
    NotProven = 'Agility from armor that is put on'
    Judge = {
        $a = (Held 'sheet' (Step 'plain').To).F; $with = Step 'with'; $without = Step 'without'
        $b = if ($with) { (Held 'sheet' $with.To).F }; $c = if ($without) { (Held 'sheet' $without.To).F }
        Check 'Mark of the Wild gives 368 armor' $(if ($a -and $b) { [math]::Abs($b.armor - $a.armor - 368) -le 1 }) "$($a.armor) to $($b.armor)"
        Check 'Without it the armor is as before' $(if ($a -and $c) { $c.armor -eq $a.armor }) "$($c.armor)"
    }
}
