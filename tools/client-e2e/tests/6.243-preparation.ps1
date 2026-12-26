# Before 6.243 and 6.244 when Shifter was the companion of Respec in Moonglade (O.7, 6.303): it stays where its player was.
# Stances stands beside the dummy in Theramore and summons it there.
@{
    Account = 'tester12'; Character = 'Stances'; NeedsCommit = '30d9bca8'
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion Shifter' }
    Watch = @{ chat = $true; pet = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'Where Shifter stands at its next login: 6.243 finds the dummy or not'
    Judge = { Check 'Shifter is beside the player' $(if (Step 'end') { (Held 'pet' $finished.At).F.name -eq 'Shifter' }) "$((Held 'pet' $finished.At).F.name)" }
}
