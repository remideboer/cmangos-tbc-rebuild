# 6.283 A spell fails when the mage has turned away before the bar is full.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Spellhaste'; NeedsCommit = '0cd5583a'
    Seconds = 100
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; cast = $true; bars = $true; enemy = $enemy }
    Facing = $false # it turns away on purpose
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # Once as it should be, so that the refusal means something.
        @{ Keys = @('1'); Every = 6000; Observe = @{ name = 'lands'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Fireball'; by = 'by=Spellhaste'; seconds = 20; setup = 'the first Fireball did not land' } }
        @{ Keys = @(); Observe = @{ name = 'pause'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('1'); Every = 60000; Observe = @{ name = 'again'; cond = 'started'; spell = 'Fireball'; seconds = 6; setup = 'the second Fireball did not begin' } }
        # Half a circle takes one second, the cast more than two.
        @{ Keys = @('A:1000'); Every = 60000; Observe = @{ name = 'refused'; cond = 'error'; text = 'in front'; seconds = 7 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2.5; seconds = 5 } }
    )
    NotProven = 'Spells without a cast bar', 'That a cast goes on while the mage turns a little'
    Problem = {
        $again = Step 'again'
        if ($again -and @(Lines 'cast' 'interrupted;spell=Fireball' | Where-Object { $_.At -gt $again.To -and $_.At -lt $again.To + 0.7 }).Count) { 'the turning itself broke the cast off' }
    }
    Judge = {
        $again = Step 'again'; $refused = Step 'refused'
        $late = @(Lines 'log' 'SPELL_DAMAGE;spell=Fireball' | Where-Object { $again -and $_.At -gt $again.To }).Count
        Check 'The spell fails: the target has to be in front' $(if ($refused) { $refused.Met }) $(if ($refused) { "$((First @(Lines 'error' | Where-Object At -ge $refused.From)).Text)" })
        Check 'and does no damage' $(if ($late) { $false } elseif (Step 'end') { $true }) "$late"
    }
}
