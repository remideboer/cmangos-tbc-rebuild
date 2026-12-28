# 6.420 A hunter tames a tiger while a companion is there. Both stay; the pet bar and the pet window are for the tiger.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Tamer'; NeedsCommit = 'bf84de33'
    Seconds = 210
    Patience = 30
    Casts = $false
    # What Passive in the menu of the portrait sends: a companion that helps would kill the tiger.
    Helpers = @{ F2 = '/say .companion summon Outfitter'; F3 = "/run SendAddonMessage('CompanionBar','Action;1;10;0','WHISPER',UnitName('player'))"; F4 = '/target Outfitter'; F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; chat = $true; own = $true; pet = $true; petbar = $true; portrait = $true; ally = 'Outfitter'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F3'); Every = 1000; Observe = @{ name = 'calm'; cond = 'wait'; wait = 2.5; seconds = 4 } }
        @{ Keys = @('F9', 'W:400'); Every = 900; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no tiger within the range of Tame Beast' } }
        # The client calls a companion the pet as long as there is no own one.
        @{ Keys = @('1'); Every = 24000; Observe = @{ name = 'tame'; cond = 'petother'; unit = 'Outfitter'; seconds = 70 } }
        @{ Keys = @(); Observe = @{ name = 'beside'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'other'; cond = 'target'; unit = 'Outfitter'; full = 0; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'Feeding the tiger', 'The face in the pet window; see the pictures'
    Problem = {
        $tame = Step 'tame'
        $other = OtherAttacker $definition.Watch.enemy
        if ($other) { $other }
        elseif ($tame -and @(Lines 'ally' 'by=Outfitter' | Where-Object { $_.At -le $tame.To }).Count) { 'Outfitter fought the tiger' }
        elseif ($timeouts -contains 'tame' -and @(Lines 'log' 'SPELL_MISSED;spell=Tame Beast').Count) { 'the tiger resisted Tame Beast' }
    }
    Judge = {
        $tame = Step 'tame'; $beside = Step 'beside'; $other = Step 'other'
        if (!$tame) { return }
        Check 'The tiger becomes the pet beside the companion' $tame.Met "$((Held 'pet' $tame.To).Text)"
        if (!$tame.Met -or !$beside) { return }
        $window = Held 'portrait' $beside.To; $bar = Held 'petbar' $beside.To
        Check 'The pet window shows the tiger' ($window.F.shown -eq 1 -and $window.F.name -notin 'Outfitter', 'none') "$($window.Text)"
        Check 'The pet bar is there' ($window.F.bar -eq 1 -and [bool] "$($bar.F.names)" -and $bar.F.level -in 30, 31) "$($bar.Text)"
        # D-87: the name of its family, and not that of the wild animal.
        Check 'The tiger is called Cat' ($window.F.name -eq 'Cat') "$($window.F.name)"
        if ($other) { Check 'Outfitter is still there' $other.Met $(if ($other.Met) { 'can be selected' } else { 'cannot be selected' }) }
    }
}
