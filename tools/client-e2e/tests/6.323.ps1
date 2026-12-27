# 6.323 A dead Bloodsail pirate brings reputation with Booty Bay and costs some with the Bloodsail Buccaneers.
# A swashbuckler that stands alone. 6.324 looks at the same numbers after a new login.
@{
    Account = 'tester13'; Character = 'Privateer'; NeedsCommit = 'a75208f7'
    Seconds = 150
    Patience = 30
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F6 = '/cast Mortal Strike'; F4 = '/cast Execute'; F5 = '/script ExpandFactionHeader(0)' }
    Watch = @{ log = $true; deaths = $true; own = $true; factions = @('Booty Bay', 'Ratchet', 'Gadgetzan', 'Everlook', 'Bloodsail Buccaneers'); starts = 'Bloodsail' }
    # It runs at 15% and comes back from behind, where the warrior does not look: Mortal Strike and Execute end it before that.
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; starts = 'Bloodsail'; full = 0; seconds = 40; clear = 'F9'; setup = 'no pirate' } }
        @{ Keys = @('W:300', 'F7'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Privateer'; seconds = 30; setup = 'no fight with the pirate' } }
        @{ Keys = @('F4', 'F6', 'F7'); Every = 800; Observe = @{ name = 'dead'; cond = 'over'; seconds = 70; setup = 'the pirate did not die' } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'window'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'The look of the reputation window: the record reads its lines'
    Problem = { if ((Step 'dead').Met -and !@(Lines 'death' 'Bloodsail').Count) { 'the fight ended without a dead pirate' } }
    Judge = {
        $window = Step 'window'
        if (!$window) { return }
        $said = @(Lines 'reputation' | ForEach-Object Text)
        Check 'The chat says that Booty Bay likes it' ([bool] @($said | Where-Object { $_ -match 'Booty Bay.* increased' }).Count) ($said -join ' ')
        Check 'and the Bloodsail Buccaneers do not' ([bool] @($said | Where-Object { $_ -match 'Bloodsail Buccaneers.* decreased' }).Count) ($said -join ' ')
        $list = "$((Held 'factions' $window.To).F.names)"
        $names = @($list -split '/' | ForEach-Object { ($_ -split ':')[0] })
        Check 'The four goblin towns are in the window' (!@('Booty Bay', 'Ratchet', 'Gadgetzan', 'Everlook' | Where-Object { $names -notcontains $_ }).Count) $list
    }
}
