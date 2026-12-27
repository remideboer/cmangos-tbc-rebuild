# 6.285 A mage as companion stands still for Arcane Missiles: five of them, and nothing else until the last.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Longshot'; NeedsCommit = '8900e962'
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Spellhaste'; F7 = '/petattack'; F9 = '/targetenemy'; F8 = '/click PetActionButton6' }
    Watch = @{ log = $true; chat = $true; ally = 'Spellhaste'; petbar = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'ally'; by = 'by=Spellhaste'; seconds = 40; setup = 'the companion did not cast' } }
        # An order waits for the spell that the companion casts. One click, so one order.
        @{ Keys = @('F8'); Every = 60000; Observe = @{ name = 'missiles'; cond = 'ally'; kind = 'spell=Arcane Missiles'; by = 'by=Spellhaste'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'all'; cond = 'wait'; wait = 12; seconds = 14 } }
    )
    NotProven = 'That it stands still, and the look of the missiles; see the pictures'
    Problem = {
        $click = Step 'missiles'
        if ($click) {
            $names = "$((Held 'petbar' $click.From).F.names)"
            if ($names -notmatch 'Arcane Missiles') { "Arcane Missiles is not on the bar of the companion: $names" }
        }
    }
    Judge = {
        if (!(Step 'all') -or !(Step 'all').Met) { return }
        $hits = @(Lines 'ally' 'spell=Arcane Missiles', 'by=Spellhaste')
        Check 'Five missiles fly' ($hits.Count -eq 5) "$($hits.Count)"
        $landed = @($hits | Where-Object { $_.Text -match '^SPELL_DAMAGE' })
        Check 'with damage' ($landed.Count -and !@($landed | Where-Object { $_.F.amount -le 0 }).Count) (($landed | ForEach-Object { $_.F.amount }) -join ', ')
        # A Fireball that was already in the air can land after the first missile.
        $first = (First $hits).At; $last = (Last $hits).At
        $others = @(Lines 'ally' 'SPELL_', 'by=Spellhaste' | Where-Object { $_.At -gt $first + 0.8 -and $_.At -lt $last -and $_.F.spell -ne 'Arcane Missiles' })
        Check 'and nothing else in between' (!$others.Count) (($others | ForEach-Object { $_.F.spell }) -join ', ')
    }
}
