# 6.111 Flurry Axe now and then gives an extra blow at once.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Proccer'; NeedsCommit = '0ebd58cd'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 240
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F5 = "/equip Flurry Axe`n/click StaticPopup1Button1" } # the axe binds when equipped
    Watch = @{ log = $true; hand = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F5'); Every = 2000; Observe = @{ name = 'axe'; cond = 'wait'; wait = 3; seconds = 5 } }
        # Attack has no range that the client can tell. The next dummy, until a blow lands.
        @{ Keys = @('F7', 'F7', 'F9'); Every = 1300; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Proccer'; seconds = 40; setup = 'no blow on the dummy' } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'two minutes'; cond = 'wait'; wait = 110; seconds = 113 } }
    )
    NotProven = 'Skullforge Reaver: it needs another two minutes and is left to a person', 'How often: one or two a minute leaves much to chance'
    Problem = { $hand = Last (Lines 'hand'); if ($hand -and $hand.F.item -ne 871) { 'the Flurry Axe is not in the hand' } }
    Judge = {
        $axe = First @(Lines 'hand' 'item=871')
        $blows = @(Lines 'log' 'SWING_', 'by=Proccer' | Where-Object { $axe -and $_.At -gt $axe.At } | ForEach-Object At)
        $gaps = @(for ($i = 1; $i -lt $blows.Count; $i++) { $blows[$i] - $blows[$i - 1] })
        $extra = @($gaps | Where-Object { $_ -lt 0.5 }).Count; $usual = $gaps.Count - $extra
        # The axe strikes every 1.5 seconds. No extra blow in two minutes can be bad luck; one after every few blows cannot.
        Check 'Now and then a second blow at once' $(if ($extra) { $extra -le $usual / 4 }) "$extra extra on $usual ordinary ones"
    }
}
