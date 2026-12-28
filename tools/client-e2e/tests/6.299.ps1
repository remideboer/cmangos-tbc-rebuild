# 6.299 Prayer of Healing on the bar of a companion heals both of us. 6.302: with the role of healer it chooses that by itself.
# The lion strikes the priest, and Life Tap costs the warlock its health.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester32'; Character = 'Sufferer'; NeedsCommit = '4f24308a'
    Seconds = 160
    Patience = 5 # the lion stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Soother'; F3 = '/say .companion role 0 healer'; F7 = '/click PetActionButton4'; F8 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; own = $true; pet = $true; ally = 'Soother'; petbar = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no lion' } }
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'bitten'; cond = 'petlow'; at = 75; seconds = 60; setup = 'the lion did not wound the companion' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'tapped'; cond = 'missing'; health = 1500; seconds = 20; setup = 'Life Tap took too little health' } }
        @{ Keys = @('F7'); Every = 6000; Observe = @{ name = 'prayer'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'spell=Prayer of Healing'; to = 'to=Sufferer'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 3 } }
        # 6.302
        @{ Keys = @('F3'); Every = 3000; Observe = @{ name = 'role'; cond = 'chat'; text = 'role set'; seconds = 10; setup = 'no role for the companion' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'again'; cond = 'wait'; wait = 9; seconds = 11 } }
        @{ Keys = @(); Observe = @{ name = 'itself'; cond = 'wait'; wait = 25; seconds = 27 } }
    )
    NotProven = 'The click itself: a macro presses the button', 'A heal from 20 yards away', 'Autocast switched on by hand: that is how it starts'
    Problem = {
        $click = Step 'prayer'
        if ($click) {
            $names = "$((Held 'petbar' $click.From).F.names)"
            if ($names -notmatch 'Prayer of Healing') { "Prayer of Healing is not on the bar of the companion: $names" }
        }
    }
    Judge = {
        $prayer = Step 'prayer'; $after = Step 'after'; $itself = Step 'itself'
        if (!$prayer) { return }
        $mine = { param($from, $to) @(Lines 'log' 'SPELL_HEAL;spell=Prayer of Healing', 'to=Sufferer' | Where-Object { $_.At -ge $from -and $_.At -le $to }) }
        $its = { param($from, $to) @(Lines 'ally' 'SPELL_HEAL;spell=Prayer of Healing', 'to=Soother' | Where-Object { $_.At -ge $from -and $_.At -le $to }) }
        Check '6.299: a click makes it cast Prayer of Healing' $prayer.Met ''
        if (!$prayer.Met -or !$after) { return }
        $low = [int] (Held 'own' ($prayer.To - 0.3)).F.health; $high = [int] (Held 'own' $after.To).F.health
        Check '6.299: my health rises' ($high -ge $low + 200) "$low to $high"
        $below = [int] (Held 'pet' ($prayer.To - 0.3)).F.health; $above = [int] (Held 'pet' ($prayer.To + 0.8)).F.health
        Check '6.299: and that of the companion' (@(& $its $prayer.From $after.To).Count -and $above -gt $below) "$below% to $above%"
        if (!$itself -or !$itself.Met) { return }
        $from = (Step 'role').To + 1
        $own = @(& $mine $from $itself.To); $both = @(& $its $from $itself.To)
        Check '6.302: as healer it does that by itself' ($own.Count -and $both.Count) "$($own.Count) times on me, $($both.Count) on itself"
    }
}
