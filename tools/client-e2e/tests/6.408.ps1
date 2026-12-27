# 6.408 As a companion Sturdy has the same health as when he plays himself, and Blessing of Kings gives him more, which fills up.
# Right after 6.408-self, whose record says his own health.
@{
    Account = 'tester24'; Character = 'Kingmaker'; NeedsCommit = 'fd7fb40d'
    Seconds = 200
    Patience = 30
    Helpers = @{ F2 = '/say .companion summon Sturdy'; F9 = '/target Sturdy' }
    Watch = @{ chat = $true; cast = $true; pet = $true; previous = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = 'Sturdy'; seconds = 15; setup = 'Sturdy could not be selected' } }
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'kings'; cond = 'buff'; who = 'target'; spell = 'Blessing of Kings'; seconds = 20; setup = 'no Blessing of Kings on Sturdy' } }
        # Some two percent of his health. Out of a fight he gets that back within seconds.
        @{ Keys = @(); Observe = @{ name = 'fill'; cond = 'wait'; wait = 30; seconds = 32 } }
    )
    NotProven = 'His strength'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Sturdy' -or "$($before.F.health)" -in '', 'nil') { 'the last login was not Sturdy himself: run 6.408-self first' }
    }
    Judge = {
        $self = [int] ("$((First (Lines 'previous')).F.health)" -replace '\D', '')
        $look = Step 'look'; $kings = Step 'kings'; $fill = Step 'fill'
        if (!$look) { return }
        $max = [int] (Held 'pet' $look.To).F.max
        Check 'As a companion he has the same health' $(if ($max) { $max -eq $self }) "$self himself, $max as a companion"
        if (!$kings -or !$kings.Met -or !$fill) { return }
        $end = Held 'pet' $fill.To; $more = [int] $end.F.max - $max
        # A tenth more stamina for a warrior without gear.
        Check 'Blessing of Kings gives him more' ($more -ge 100 -and $more -le 300) "$max to $($end.F.max)"
        Check 'His health fills up to the new maximum' ([int] $end.F.health -eq 100) "$($end.F.health) percent"
    }
}
