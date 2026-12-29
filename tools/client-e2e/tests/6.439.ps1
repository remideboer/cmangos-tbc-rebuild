# 6.439 Blessing of Sacrifice on a companion: a part of every blow on it hurts the paladin, and Divine Shield stops that.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester32'; Character = 'Martyr'; NeedsCommit = '4f24308a'
    Seconds = 150
    Patience = 5 # the lion stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion summon Consoler'; F5 = '/target Consoler'; F8 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; cast = $true; own = $true; auras = $true; targetBuffs = $true; ally = 'Consoler'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no lion' } }
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'bitten'; cond = 'ally'; kind = 'SWING_DAMAGE'; by = "by=$enemy"; to = 'to=Consoler'; seconds = 40; setup = 'the lion did not bite the companion' } }
        @{ Keys = @('F5'); Every = 900; Observe = @{ name = 'friend'; cond = 'unit'; who = 'target'; unit = 'Consoler'; seconds = 10; setup = 'the companion was not selected' } }
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'blessing'; cond = 'buff'; who = 'target'; spell = 'Blessing of Sacrifice'; seconds = 10; setup = 'no Blessing of Sacrifice on the companion' } }
        # The blessing itself draws the lion to the paladin for a while (round 28).
        @{ Keys = @(); Observe = @{ name = 'again'; cond = 'ally'; kind = 'SWING_'; by = "by=$enemy"; to = 'to=Consoler'; seconds = 40; setup = 'the lion did not turn to the companion again' } }
        @{ Keys = @(); Observe = @{ name = 'shared'; cond = 'wait'; wait = 12; seconds = 14 } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Divine Shield'; seconds = 8; setup = 'no Divine Shield' } }
        @{ Keys = @(); Observe = @{ name = 'safe'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'How large the part is'
    Judge = {
        $enemy = 'Hulking Mountain Lion'
        $shared = Step 'shared'; $shield = Step 'shield'; $safe = Step 'safe'
        if (!$shared) { return }
        # A blow that the paladin takes over whole is a miss on the companion; the part of the paladin tells it from a dodge.
        $parts = @(Lines 'ally' 'spell=Blessing of Sacrifice', 'to=Martyr')
        $bites = { param($from, $to) @(Lines 'ally' 'SWING_', "by=$enemy", 'to=Consoler' | Where-Object { $blow = $_; $blow.At -gt $from -and $blow.At -le $to -and ([int] $blow.F.amount -gt 0 -or @($parts | Where-Object { [math]::Abs($_.At - $blow.At) -lt 0.15 }).Count) }) }
        $falls = { param($from, $to)
            $last = (Held 'own' $from).F.health
            foreach ($line in @(Lines 'own' | Where-Object { $_.At -gt $from -and $_.At -le $to })) {
                if ([int] $line.F.health -lt [int] $last) { $line }
                $last = $line.F.health
            }
        }
        $bitten = @(& $bites $shared.From ($shared.To - 0.3)); $fell = @(& $falls $shared.From $shared.To)
        Check 'My health falls when the companion is bitten' $(if ($bitten.Count -ge 2) { $fell.Count -ge 1 }) "$($bitten.Count) bites, my health fell $($fell.Count) times"
        $told = @(Lines 'log' 'to=Martyr', 'spell=Blessing of Sacrifice' | Where-Object { $_.At -gt $shared.From -and $_.At -le $shared.To -and $_.F.amount -gt 0 })
        Check 'and my combat log shows it' $(if ($bitten.Count -ge 2) { [bool] $told.Count }) $(if ($told.Count) { $told[0].Text } else { 'no line' })
        if (!$shield -or !$shield.Met -or !$safe) { return }
        $still = @(& $bites ($shield.To + 0.3) $safe.To); $hurt = @(& $falls ($shield.To + 0.3) $safe.To)
        Check 'Divine Shield stops that' $(if ($hurt.Count) { $false } elseif ($still.Count -ge 2) { $true }) "$($still.Count) bites, my health fell $($hurt.Count) times"
    }
}
