# 6.298 Blizzard of a mage as companion lies on the ground at the selected enemy, and hurts every enemy there.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester32'; Character = 'Overseer'; NeedsCommit = '4f24308a'
    Seconds = 100
    Patience = 5 # the dummies stay in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Snowfall'; F7 = '/click PetActionButton4'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; ally = 'Snowfall'; petbar = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 60000; Observe = @{ name = 'storm'; cond = 'ally'; kind = 'spell=Blizzard'; by = 'by=Snowfall'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'waves'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'Where the snow lies; see the pictures', 'The click itself: a macro presses the button'
    Problem = {
        $click = Step 'storm'
        if ($click) {
            $names = "$((Held 'petbar' $click.From).F.names)"
            if ($names -notmatch 'Blizzard') { "Blizzard is not on the bar of the companion: $names" }
        }
    }
    Judge = {
        $storm = Step 'storm'; $waves = Step 'waves'
        if (!$storm) { return }
        $hits = @(Lines 'ally' 'spell=Blizzard', 'by=Snowfall' | Where-Object { $_.Text -match '(DAMAGE|MISSED)' })
        Check 'Blizzard comes after the click' $storm.Met "$($hits.Count) hits"
        if (!$storm.Met -or !$waves) { return }
        # The dummies have one name. What lands at the same moment lands on different ones.
        $sizes = @(foreach ($hit in $hits) { @($hits | Where-Object { $_.At -ge $hit.At -and $_.At -lt $hit.At + 0.3 }).Count })
        $most = [int] ($sizes | Measure-Object -Maximum).Maximum
        Check 'every wave hurts more than one enemy' ($most -ge 2) "$most at once"
        $span = (Last $hits).At - (First $hits).At
        Check 'wave after wave' ($span -ge 4) ('{0:0.0} s' -f $span)
    }
}
