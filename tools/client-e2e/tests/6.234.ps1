# 6.234 Improved Scorch: Fire Vulnerability grows to five, and fire does fifteen percent more damage.
$enemy = 'Theramore Combat Dummy'
# One resist leaves time for another; the vulnerability lasts 30 seconds.
$blast = @{ cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Fire Blast'; by = 'by=Igniter'; seconds = 24; setup = 'Fire Blast did not land' }
@{
    Account = 'tester15'; Character = 'Igniter'; NeedsCommit = '0cd5583a'
    Seconds = 190
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; markStacks = 'Fire Vulnerability'; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # Ready again after 8 seconds.
        @{ Keys = @('1'); Every = 1700; Observe = $blast + @{ name = 'before 1' } }
        @{ Keys = @('1'); Every = 1700; Observe = $blast + @{ name = 'before 2' } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'five'; cond = 'stacks'; who = 'target'; spell = 'Fire Vulnerability'; count = 5; seconds = 30 } }
        @{ Keys = @('1'); Every = 1700; Observe = $blast + @{ name = 'after 1' } }
        @{ Keys = @('1'); Every = 1700; Observe = $blast + @{ name = 'after 2' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The exact fifteen percent: two casts on each side differ by some percent', 'That another mage profits too'
    Judge = {
        $five = Step 'five'
        Check 'Five times Scorch gives Fire Vulnerability five' $(if ($five) { $five.Met }) (((Lines 'markstacks') | ForEach-Object { $_.F.now }) -join ', ')
        if (!$five.Met) { return }
        # A critical spell does one and a half times the damage.
        $all = @(Lines 'log' 'SPELL_DAMAGE;spell=Fire Blast;', 'by=Igniter' | ForEach-Object {
            [pscustomobject]@{ At = $_.At; Plain = ($_.F.amount + $_.F.resisted) / $(if ($_.F.crit) { 1.5 } else { 1 }) } })
        $before = @($all | Where-Object At -le $five.From | ForEach-Object Plain); $after = @($all | Where-Object At -gt $five.To | ForEach-Object Plain)
        $more = if ($before.Count -ge 2 -and $after.Count -ge 2) { ($after | Measure-Object -Average).Average / ($before | Measure-Object -Average).Average }
        Check 'Fire Blast does about 15% more' $(if ($more) { $more -ge 1.05 -and $more -le 1.26 }) ('{0} before, {1} after' -f (($before | ForEach-Object { '{0:0}' -f $_ }) -join ' and '), (($after | ForEach-Object { '{0:0}' -f $_ }) -join ' and '))
    }
}
