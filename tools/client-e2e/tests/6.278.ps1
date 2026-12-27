# 6.278 A priest as companion lets Shadow Word: Pain run out before it casts it again.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester28'; Character = 'Captain'; NeedsCommit = '3cd9f971'
    Seconds = 170
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Umbral'; F8 = '/petattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; marks = $true; caster = 'Umbral'; ally = 'Umbral'; allyPeriodic = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F8'); Every = 4000; Observe = @{ name = 'pain'; cond = 'debuff'; who = 'target'; spell = 'Shadow Word: Pain'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'minute'; cond = 'wait'; wait = 45; seconds = 48 } }
    )
    NotProven = 'A fight with an enemy that strikes back'
    Judge = {
        $pain = Step 'pain'; $minute = Step 'minute'
        if (!$pain) { return }
        Check 'Shadow Word: Pain is on the enemy' $pain.Met "$((Held 'marks' $pain.To).F.names)"
        if (!$pain.Met -or !$minute) { return }
        $ticks = @(Lines 'ally' 'SPELL_PERIODIC_DAMAGE;spell=Shadow Word: Pain', 'by=Umbral')
        # One every 3 seconds, and perhaps a pause between two of the spell.
        Check 'It takes health every 3 seconds' ($ticks.Count -ge 11) "$($ticks.Count) times in 45 s"
        $casts = @(Lines 'caster' 'success;spell=Shadow Word: Pain')
        $gaps = @(for ($i = 1; $i -lt $casts.Count; $i++) { $casts[$i].At - $casts[$i - 1].At })
        # 18 seconds.
        Check 'It is cast again when it has run out, not before' $(if ($gaps.Count) { !@($gaps | Where-Object { $_ -lt 17.4 }).Count }) "$($casts.Count) casts, seconds between: $(($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')"
    }
}
