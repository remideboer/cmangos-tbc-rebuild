# 6.241 Fireball (Rank 1) does what its tooltip says: 14 to 22, and 2 more from level 5 on, and not every time the same.
$bear = 'Young Forest Bear'
@{
    Account = 'tester4'; Character = 'Sheepish'; NeedsCommit = '5086d4cc'
    Seconds = 130
    Patience = 5 # the bear can fight on: no logout, the client is closed
    Helpers = @{ F9 = "/target $bear"; F8 = '/stopattack' }
    Watch = @{ log = $true; cast = $true; own = $true; enemy = $bear }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $bear; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no bear within the range of Fireball' } }
        # Seven or eight kill the bear.
        @{ Keys = @('F8', '2'); Every = 800; Observe = @{ name = 'burn'; cond = 'death'; unit = $bear; seconds = 60 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The text of the tooltip itself: the two numbers are those of the client data', 'Other spells'
    Problem = { $n = @(Lines 'log' 'SPELL_DAMAGE;spell=Fireball', 'by=Sheepish').Count; if ($n -lt 5) { "only $n Fireballs landed" } }
    Judge = {
        # A critical one is half as much again. What is resisted still counts.
        $all = @(Lines 'log' 'SPELL_DAMAGE;spell=Fireball', 'by=Sheepish' | Where-Object { !$_.F.crit } | ForEach-Object { $_.F.amount + $_.F.resisted + $_.F.absorbed })
        $told = $all -join ', '
        Check 'Every Fireball is within 16 and 24' $(if ($all.Count -ge 4) { !@($all | Where-Object { $_ -lt 16 -or $_ -gt 24 }).Count }) $told
        # With nine values, four the same happen once in 700 times.
        Check 'They differ' $(if ($all.Count -ge 4) { @($all | Select-Object -Unique).Count -ge 2 }) $told
    }
}
