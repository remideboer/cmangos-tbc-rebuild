# 6.331 Hemorrhage gives a combo point and leaves its debuff.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Shiv'; NeedsCommit = '046f4d30'
    Seconds = 80
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/stopattack'; F6 = '/cast Hemorrhage' }
    Watch = @{ log = $true; cast = $true; combo = $true; marks = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 3; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F6'); Every = 1300; Observe = @{ name = 'strike'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Hemorrhage'; by = 'by=Shiv'; seconds = 25; setup = 'Hemorrhage did not land' } }
        @{ Keys = @('F8'); Every = 1300; Observe = @{ name = 'end'; cond = 'wait'; wait = 1.2; seconds = 3 } }
    )
    NotProven = 'That others do more damage to it'
    Judge = {
        $hit = First (Lines 'log' 'SPELL_DAMAGE;spell=Hemorrhage', 'by=Shiv')
        $end = Step 'end'
        if ($hit -and $end) {
            $before = (Held 'combo' ($hit.At - 0.5)).F.count; $after = (Held 'combo' $end.To).F.count
            Check 'Hemorrhage gives a combo point' ($after -gt $before) "$before to $after"
            $marks = "$((Held 'marks' $end.To).F.names)"
            Check 'and leaves its debuff' (($marks -split '/') -contains 'Hemorrhage') $marks
        }
    }
}
