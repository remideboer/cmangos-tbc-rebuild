# 6.329 Devastate puts Sunder Armor on the enemy and does more with every stack; Shield Slam adds the block value of the shield.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Defender'; NeedsCommit = '046f4d30'
    Seconds = 210
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F5 = '/cast Bloodrage' }
    Watch = @{ log = $true; stance = $true; cast = $true; markStacks = 'Sunder Armor'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 3; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('2'); Every = 1500; Observe = @{ name = 'defensive'; cond = 'stance'; form = 2; seconds = 15; setup = 'no Defensive Stance' } }
        @{ Keys = @('F7', '3', 'F5', '3'); Every = 900; Observe = @{ name = 'five'; cond = 'stacks'; who = 'target'; spell = 'Sunder Armor'; count = 5; seconds = 90 } }
        @{ Keys = @('F7', '3'); Every = 900; Observe = @{ name = 'full'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Devastate'; by = 'by=Defender'; seconds = 30 } }
        @{ Keys = @('F7', '4'); Every = 900; Observe = @{ name = 'slam'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Shield Slam'; by = 'by=Defender'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'That Shield Slam takes a buff away'
    Judge = {
        $five = Step 'five'
        $most = [int] (Lines 'markstacks' | ForEach-Object { $_.F.now } | Measure-Object -Maximum).Maximum
        $hits = @(Lines 'log' 'SPELL_DAMAGE;spell=Devastate', 'by=Defender')
        Check 'Devastate brings Sunder Armor to five' $(if ($five) { if ($five.Met) { $true } elseif ($hits.Count -ge 6) { $false } }) "$most after $($hits.Count) times"
        # A critical one does twice as much. 35 more with every stack.
        $plain = @($hits | ForEach-Object { [pscustomobject]@{ Stacks = [int] (Held 'markstacks' ($_.At - 0.3)).F.now; Amount = ($_.F.amount + $_.F.blocked) / $(if ($_.F.crit) { 2 } else { 1 }) } })
        $few = @($plain | Where-Object Stacks -le 1 | ForEach-Object Amount); $many = @($plain | Where-Object Stacks -ge 4 | ForEach-Object Amount)
        $less = ($few | Measure-Object -Average).Average; $more = ($many | Measure-Object -Average).Average
        Check 'and does more with it' $(if ($few.Count -and $many.Count) { $more - $less -ge 60 }) ('{0:0} to {1:0}' -f $less, $more)
        $slam = First (Lines 'log' 'SPELL_DAMAGE;spell=Shield Slam', 'by=Defender')
        if (Step 'slam') {
            $did = if ($slam) { ($slam.F.amount + $slam.F.blocked) / $(if ($slam.F.crit) { 2 } else { 1 }) }
            Check 'Shield Slam does more than the 440 of its tooltip' $(if ($slam) { $did -gt 440 }) "$did"
        }
    }
}
