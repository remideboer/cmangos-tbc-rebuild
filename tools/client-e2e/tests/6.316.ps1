# 6.316 Conflagrate is dark until the own Immolate burns on the enemy, and takes that Immolate away.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Lifetap'; NeedsCommit = 'c753a0bd'
    Seconds = 85
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; cast = $true; marks = $true; button = 8; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 7; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('7'); Every = 3500; Observe = @{ name = 'immolate'; cond = 'debuff'; who = 'target'; spell = 'Immolate'; seconds = 15; setup = 'no Immolate on the dummy' } }
        @{ Keys = @(); Observe = @{ name = 'burns'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('8'); Every = 1700; Observe = @{ name = 'conflagrate'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Conflagrate'; by = 'by=Lifetap'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.5; seconds = 3 } }
    )
    NotProven = 'The Immolate of another warlock'
    Judge = {
        $before = Step 'before'; $burns = Step 'burns'; $end = Step 'end'
        if ($before) {
            $clean = "$((Held 'marks' $before.To).F.names)" -notmatch 'Immolate'
            Check 'Conflagrate is dark without Immolate' $(if ($clean) { (Held 'button' $before.To).F.lit -eq 0 }) (Held 'button' $before.To).Text
        }
        if ($burns) { Check 'It lights up with Immolate' ((Held 'button' $burns.To).F.lit -eq 1) (Held 'button' $burns.To).Text }
        $hit = First (Lines 'log' 'SPELL_DAMAGE;spell=Conflagrate', 'by=Lifetap')
        Check 'It does damage' $(if ($hit) { $true } elseif ($timeouts -contains 'conflagrate') { $false }) "$($hit.F.amount)"
        if ($hit -and $end) {
            $marks = "$((Held 'marks' $end.To).F.names)"
            Check 'and takes Immolate away' (($marks -split '/') -notcontains 'Immolate') $marks
            Check 'It is dark again' ((Held 'button' $end.To).F.lit -eq 0) (Held 'button' $end.To).Text
        }
    }
}
