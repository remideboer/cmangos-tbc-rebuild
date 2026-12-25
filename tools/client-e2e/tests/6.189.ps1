# 6.189 Divine Shield makes every blow and Frostbolt miss for its time, and healing works. 6.190: Forbearance refuses Blessing of Protection
# for a minute; then that keeps off blows.
$enemy = 'Defias Rogue Wizard'
@{
    Account = 'tester13'; Character = 'Aegis'; NeedsCommit = '260a714d'
    Place = @{ map = 0; x = -8993.8; y = -990.1; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 240
    Patience = 5 # the wizard lives on: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F4 = '/cast [target=player] Holy Light'; F3 = '/cast [target=player] Blessing of Protection' }
    Watch = @{ log = $true; own = $true; auras = $true; cast = $true; combat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 40; clear = 'F9'; setup = 'no wizard in sight' } }
        # It notices the paladin from nearby. Nobody strikes it: it has to live on.
        @{ Keys = @('W:400', 'F8'); Every = 1500; Observe = @{ name = 'pull'; cond = 'log'; kind = '_DAMAGE'; by = "by=$enemy"; seconds = 50; setup = 'the wizard did not attack' } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Divine Shield'; seconds = 10; setup = 'no Divine Shield' } }
        @{ Keys = @('F4'); Every = 3500; Observe = @{ name = 'heal'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'spell=Holy Light'; seconds = 9 } }
        @{ Keys = @(); Observe = @{ name = 'off'; cond = 'faded'; who = 'player'; spell = 'Divine Shield'; seconds = 14 } }
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'refused'; cond = 'error'; seconds = 9 } }
        # The blows of a minute; Holy Light is ready long before the next step.
        @{ Keys = @('F4'); Every = 9000; Observe = @{ name = 'rested'; cond = 'clean'; who = 'player'; spell = 'Forbearance'; seconds = 65 } }
        @{ Keys = @('F3'); Every = 1700; Observe = @{ name = 'protect'; cond = 'buff'; who = 'player'; spell = 'Blessing of Protection'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'gone'; cond = 'faded'; who = 'player'; spell = 'Blessing of Protection'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The word Immune over the head of the character; see the pictures', 'That Blessing of Protection lets a Frostbolt through: the wizard may have no mana by then'
    Problem = { OtherAttacker 'Defias Rogue Wizard' }
    Judge = {
        $hits = @(Lines 'log' 'by=Defias Rogue Wizard', '_DAMAGE;'); $missed = @(Lines 'log' 'by=Defias Rogue Wizard', 'how=IMMUNE')
        $shield = First @(Spans 'buffs' 'Divine Shield')
        if (!$shield) { return }
        $end = if ($shield.To) { $shield.To } else { $finished.At }
        $in = { param($all, $from, $to) @($all | Where-Object { $_.At -gt $from + 0.2 -and $_.At -lt $to - 0.1 }) }
        $through = @(& $in $hits $shield.From $end); $kept = @(& $in $missed $shield.From $end)
        Check 'Nothing hurts under Divine Shield' $(if ($through.Count) { $false } elseif ($kept.Count) { $true }) "$($through.Count) hits, $($kept.Count) times Immune"
        $heal = @(& $in @(Lines 'log' 'SPELL_HEAL;spell=Holy Light', 'to=Aegis') $shield.From $end)
        Check 'Holy Light heals under it' $(if ($heal.Count) { $true } elseif ($timeouts -contains 'heal') { $false }) "$($heal.Count) times"
        $later = First @($hits | Where-Object At -gt ($end - 0.1))
        Check 'The wizard hurts again afterwards' $(if ($later) { $true } elseif ($shield.To -and $finished.At - $end -gt 20) { $false }) $(if ($later) { '{0:0.0} s later' -f ($later.At - $end) } else { 'no blow' })
        $tired = First @(Spans 'debuffs' 'Forbearance')
        $long = if ($tired -and $tired.To) { $tired.To - $tired.From }
        Check 'Forbearance lasts a minute' $(if ($long) { [math]::Abs($long - 60) -le 1.5 } elseif (!$tired -or $finished.At - $tired.From -gt 63) { $false }) $(if ($long) { '{0:0.0} s' -f $long } else { 'not seen, or it stays' })
        $bless = @(Spans 'buffs' 'Blessing of Protection'); $no = Step 'refused'
        $early = @($bless | Where-Object { $tired -and $_.From -lt $(if ($tired.To) { $tired.To - 0.2 } else { $finished.At }) })
        Check 'It refuses Blessing of Protection' $(if ($early.Count) { $false } elseif ($no -and $no.Met) { $true }) $(if ($early.Count) { 'it was cast' } elseif ($no) { "$((First @(Lines 'error' | Where-Object At -ge $no.From)).Text)" })
        $last = First @($bless | Where-Object { $tired -and $tired.To -and $_.From -ge $tired.To - 0.2 })
        Check 'After the minute it works' $(if ($last) { $true } elseif ($timeouts -contains 'protect') { $false }) $(if ($last) { '{0:0.0} s later' -f ($last.From - $tired.To) } else { 'not cast' })
        if (!$last) { return }
        $stop = if ($last.To) { $last.To } else { $finished.At }
        $blows = @(& $in @($hits | Where-Object Text -like 'SWING_*') $last.From $stop); $kept = @(& $in @($missed | Where-Object Text -like 'SWING_*') $last.From $stop)
        Check 'and keeps off blows' $(if ($blows.Count) { $false } elseif ($kept.Count) { $true }) "$($blows.Count) blows, $($kept.Count) times Immune"
    }
}
