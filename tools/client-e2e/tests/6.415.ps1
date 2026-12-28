# 6.415 Alone with nine companions: a raid of ten is formed, all nine fight along, and End raid sends the second party home.
$ten = & (Join-Path $PSScriptRoot '..\raid-of-ten.ps1')
$enemy = 'Theramore Combat Dummy'
$raid = $ten.Steps; $raid[2].Observe.Remove('setup') # here it is what the test is about
@{
    Account = 'tester30'; Character = 'Raidlead'; NeedsCommit = 'a3cbc70d'
    Seconds = 190
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Company = $true
    Ten = $ten
    Helpers = $ten.Helpers + @{ F6 = $ten.EndRaid; F7 = '/startattack'; F8 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ chat = $true; log = $true; ally = $ten.First + $ten.Second; enemy = $enemy }
    Steps = $raid + @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('W:300', 'F7'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 30; setup = 'no blow on the dummy' } }
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'fight'; cond = 'wait'; wait = 25; seconds = 27 } }
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'end raid'; cond = 'chat'; text = 'The raid is over'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'left'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'A click on Form raid and End raid in the menu of a portrait: the test sends what the menu sends', 'The chat commands .companion raid on and off', 'Nine portraits in two rows: see the pictures, with the CompanionPartyBar of this version'
    Judge = {
        $ten = $definition.Ten
        $four = & $ten.There 'four'; $nine = & $ten.There 'nine'; $raid = Step 'raid'
        if (!$raid) { return }
        Check 'Four companions come' $(if ($null -ne $four) { $four.Count -eq 4 }) ($four -join ', ')
        Check 'A raid is formed' $raid.Met "$((Last @(Lines 'chat')).Text)"
        if (!$raid.Met -or !(Step 'nine')) { return }
        Check 'and nine are there' $(if ($null -ne $nine) { $nine.Count -eq 9 }) ($nine -join ', ')
        if ((Step 'fight') -and $nine) {
            $idle = @($nine | Where-Object { !@(Lines 'ally' "by=$_;", 'to=Theramore Combat Dummy').Count })
            Check 'All of them attack the dummy' (!$idle.Count) $(if ($idle.Count) { "not: $($idle -join ', ')" } else { "$($nine.Count) of $($nine.Count)" })
        }
        $end = Step 'end raid'; $left = & $ten.There 'left'
        if (!$end) { return }
        Check 'End raid ends it' $end.Met ''
        if ($end.Met -and (Step 'left')) {
            Check 'and the first four stay' $(if ($null -ne $left) { (($left | Sort-Object) -join ',') -eq (($ten.First | Sort-Object) -join ',') }) ($left -join ', ')
        }
    }
}
