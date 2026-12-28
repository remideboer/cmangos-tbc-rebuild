# 6.294 A shaman as companion sets one totem of each element in the fight, and leaves them standing.
# A dummy is neutral and strikes nobody: a Searing Totem leaves it alone. The lion fights back.
# It may take the companion first: foul counts its blows at both.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester28'; Character = 'Redeemer'; NeedsCommit = '3cd9f971'
    Seconds = 180
    Patience = 5 # somebody can still be in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Rager'; F8 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; auras = $true; caster = 'Rager'; ally = 'Rager'; helpers = @('Searing Totem'); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no lion' } }
        @{ Keys = @('W:500'); Every = 1300; Observe = @{ name = 'pull'; cond = 'foul'; by = $enemy; seconds = 40; setup = 'the lion did not attack' } }
        @{ Keys = @('F8'); Every = 4000; Observe = @{ name = 'skin'; cond = 'buff'; who = 'player'; spell = 'Stoneskin'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'stand'; cond = 'wait'; wait = 18; seconds = 21 } }
    )
    NotProven = 'The bar of the companion with autocast on: that is how it starts', 'New totems after the old ones have gone'
    Judge = {
        $skin = Step 'skin'; $stand = Step 'stand'
        if (!$skin) { return }
        Check 'I get Stoneskin' $skin.Met "$((Held 'buffs' $skin.To).F.names)"
        if (!$stand) { return }
        $wanted = 'Stoneskin Totem', 'Searing Totem', 'Healing Stream Totem', 'Windfury Totem'
        # 8516 is the extra blow that Windfury Totem gives.
        $counts = @($wanted | ForEach-Object { @(Lines 'caster' "success;spell=$_;" | Where-Object { $_.F.id -ne 8516 }).Count })
        $seen = (0..3 | ForEach-Object { "$($counts[$_])x $($wanted[$_])" }) -join ', '
        Check 'One totem of each element' (!@($counts | Where-Object { $_ -lt 1 }).Count) $seen
        # They stand for 45 seconds or longer.
        Check 'and no new ones while they stand' $(if (@($counts | Where-Object { $_ }).Count) { !@($counts | Where-Object { $_ -gt 1 }).Count }) $seen
        $bolts = @(Lines 'helper' 'SPELL_DAMAGE').Count
        # TotemAI: a neutral creature is only an enemy when it attacks.
        $fights = @(Lines 'log' "by=$($definition.Watch.enemy)").Count + @(Lines 'ally' "by=$($definition.Watch.enemy)").Count
        Check 'Searing Totem shoots at the enemy' $(if ($bolts -ge 3) { $true } elseif ($fights) { $false }) $(if ($bolts -or $fights) { "$bolts bolts" } else { 'the enemy attacks nobody' })
    }
}
