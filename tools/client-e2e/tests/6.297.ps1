# 6.297 The client draws the portrait of a companion in the pet window. It crashed there when it knew only half of the GUID (D-46).
# A change of the window size makes the client draw it again; here a macro asks for the same, so the window stays as it is.
@{
    Account = 'tester'; Character = 'Readiness'; NeedsCommit = '2d89c2a4'
    Seconds = 110
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion Execute'; F3 = '/say .companion dismiss'
        F5 = '/script PetFrame:Show() SetPortraitTexture(PetPortrait,"pet") ClientE2EDrawn=(ClientE2EDrawn or 0)+1' }
    Watch = @{ chat = $true; portrait = $true; combat = $true }
    Steps = @(
        # Also at once, while the client may not know the companion yet.
        @{ Keys = @('F2', 'F5', 'F5', 'F5'); Every = 1200; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F5'); Every = 500; Observe = @{ name = 'draw'; cond = 'wait'; wait = 15; seconds = 18 } }
        @{ Keys = @('F3', 'F5'); Every = 900; Observe = @{ name = 'dismiss'; cond = 'chat'; text = 'dismissed'; seconds = 12; setup = 'companion was not dismissed' } }
        # The link to a companion that is gone.
        @{ Keys = @('F5'); Every = 500; Observe = @{ name = 'none'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F2', 'F5', 'F5', 'F5'); Every = 1200; Observe = @{ name = 'back'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'companion was not summoned again' } }
        @{ Keys = @('F5'); Every = 500; Observe = @{ name = 'again'; cond = 'wait'; wait = 5; seconds = 8 } }
    )
    NotProven = 'The change of the window size itself', 'The face in the portrait: see the pictures'
    Judge = {
        $times = @('draw', 'again' | ForEach-Object { $step = Step $_; if ($step) { (Held 'portrait' $step.To).F.drawn - (Held 'portrait' $step.From).F.drawn } })
        Check 'The client draws the portrait many times and stays' $(if ($times.Count -eq 2 -and $times[0] -ge 10 -and $times[1] -ge 3) { $true }) "$($times -join ' and ') times"
        $draw = Step 'draw'
        Check 'It is that of the companion' $(if ($draw) { (Held 'portrait' $draw.To).F.name -eq 'Execute' }) "$((Held 'portrait' $draw.To).F.name)"
    }
}
