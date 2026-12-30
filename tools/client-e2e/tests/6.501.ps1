# 6.501 A companion in need drinks a potion. Nobody heals Swiller; the lion is five levels higher and bites it down in about three and a half minutes.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester37'; Character = 'Barkeep'; NeedsCommit = '87bb6840'
    Seconds = 330
    Casts = $false # the companion fights
    Patience = 5 # the lion can still be fighting: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion summon Swiller'; F8 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ chat = $true; ally = 'Swiller'; enemy = $enemy; own = $true; member = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no lion' } }
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'bitten'; cond = 'ally'; kind = 'SWING_DAMAGE'; by = "by=$enemy"; to = 'to=Swiller'; seconds = 40; setup = 'the lion did not bite the companion' } }
        @{ Keys = @(); Observe = @{ name = 'drink'; cond = 'ally'; kind = 'SPELL_HEAL'; by = 'by=Swiller'; to = 'to=Swiller'; seconds = 240 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The second potion, two minutes after the first: the fight would have to last six minutes', 'The movement of drinking: see the picture'
    Judge = {
        if (!(Step 'drink')) { return }
        $heal = First @(Lines 'ally' 'SPELL_HEAL', 'by=Swiller', 'to=Swiller')
        $least = (@(Lines 'member' 'name=Swiller') | ForEach-Object { 100 * $_.F.health / $_.F.max } | Measure-Object -Minimum).Minimum
        # Without a drink it only counts when Swiller was in need: below 35 percent (CompanionConsumables).
        Check 'In need Swiller drinks a Healing Potion' $(if ($heal) { $heal.F.spell -eq 'Healing Potion' } elseif ($least -lt 33) { $false }) $(if ($heal) { "$($heal.F.spell), $($heal.F.amount) health" } else { 'least health {0:0} percent' -f $least })
        if (!$heal) { return }
        $before = Last @(Lines 'member' 'name=Swiller' | Where-Object { $_.At -lt $heal.At -and [int] $_.F.health -lt [int] $_.F.max })
        $percent = if ($before) { 100 * $before.F.health / $before.F.max }
        Check 'and only in need: below 35 percent of its health' $(if ($before) { $percent -le 40 }) ('{0:0} percent, the last that the client knew' -f $percent)
    }
}
