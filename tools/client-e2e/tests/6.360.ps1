# 6.360 With free equipment a weapon that the mage never learned stops at 5 and never crits; a bow brings its Shoot along.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester17'; Character = 'Dabbler'; NeedsCommit = 'b028676b'; Setting = 'FreeEquipment.Enable'
    Seconds = 380
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/equip Shortsword'; F5 = '/equip Worn Shortbow'; F8 = "/targetenemy [noexists]`n/startattack"; F9 = '/targetenemy' }
    Watch = @{ log = $true; hand = $true; skill = 'Swords'; sheet = $true; known = @('Shoot'); enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'bare'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'sword'; cond = 'wait'; wait = 3; seconds = 5 } }
        # Another dummy every time, until one is within reach.
        @{ Keys = @('F9', 'F8'); Every = 1500; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Dabbler'; seconds = 40; setup = 'no blow on a dummy' } }
        # A point comes with one blow in six: 23 blows of 2.6 seconds, and hardly ever more than 50.
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'five'; cond = 'skill'; skill = 'Swords'; rank = 5; seconds = 220 } }
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'more'; cond = 'wait'; wait = 55; seconds = 57 } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'bow'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'That the skill grows five times slower', 'A shot with the bow'
    Problem = {
        $bare = Step 'bare'; $sword = Step 'sword'
        if ($bare -and (Held 'hand' $bare.To).F.item -ne 'none') { 'the sword is worn already: only a new start of the world puts it back in the bag' }
        elseif ($sword -and (Held 'hand' $sword.To).F.item -ne 2131) { 'the sword is not worn (6.358)' }
    }
    Judge = {
        $bare = Step 'bare'; $sword = Step 'sword'; $five = Step 'five'; $more = Step 'more'; $bow = Step 'bow'
        $blows = @(Lines 'log' 'SWING_', 'by=Dabbler')
        if ($five) {
            $tries = @($blows | Where-Object At -le $five.To).Count
            $now = Held 'skill' $five.To
            Check 'Swords grows to 5' $(if ($five.Met) { $true } elseif ($tries -ge 60) { $false }) "$($now.Text), $tries blows"
        }
        if ($more) {
            $after = @($blows | Where-Object { $_.At -gt $five.To -and $_.At -le $more.To }).Count
            $most = (@(Lines 'skill' | ForEach-Object { $_.F.rank }) | Measure-Object -Maximum).Maximum
            Check 'and stays at 5 of 5' $(if ($most -gt 5 -or (Last (Lines 'skill')).F.max -ne 5) { $false } elseif ($after -ge 15) { $true }) "highest $most, maximum $((Last (Lines 'skill')).F.max), $after blows at 5"
        }
        # A few dozen blows without a critical one prove little; the character window has the chance.
        if ($sword) {
            $was = (Held 'sheet' $bare.To).F.crit; $is = (Held 'sheet' $sword.To).F.crit
            Check 'The sword takes the chance on a critical blow away' $(if ($null -ne $was -and $was -gt 0) { $is -eq 0 }) "$($was / 100)% without, $($is / 100)% with"
        }
        $landed = @($blows | Where-Object Text -like 'SWING_DAMAGE*')
        Check 'No blow is critical' $(if (@($landed | Where-Object { $_.F.crit }).Count) { $false } elseif ($landed.Count -ge 20) { $true }) "$($landed.Count) blows landed"
        if ($bow) {
            # A mage has the Shoot of its wand already; that of the bow has the same name.
            $had = @("$((Held 'known' $five.From).F.names)" -split '/' | Where-Object { $_ }).Count; $has = @("$((Held 'known' $bow.To).F.names)" -split '/' | Where-Object { $_ }).Count
            Check 'With the bow one more Shoot is in the book' ($has -eq $had + 1) "$had, then $has"
        }
    }
}
