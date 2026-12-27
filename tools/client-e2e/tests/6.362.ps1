# 6.362 With free equipment plate costs a mage a quarter of the damage and four fifths of the critical chance.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester17'; Character = 'Ironmage'; NeedsCommit = 'b028676b'; Setting = 'FreeEquipment.Enable'
    Seconds = 330
    Patience = 40
    Helpers = @{ F5 = "/equip Imperial Plate Chest`n/click StaticPopup1Button1"; F6 = '/run PickupInventoryItem(5) PutItemInBackpack()'; F9 = '/targetenemy'; F10 = '/targetenemy' } # the plate binds when equipped
    Watch = @{ log = $true; cast = $true; sheet = $true; bag = @(12422); enemy = $enemy }
    Steps = @(
        # A second run begins with the plate on.
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'bare'; cond = 'wait'; wait = 16; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'rested'; mana = 1300; seconds = 120; setup = 'too little mana' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'light'; cond = 'wait'; wait = 36; seconds = 38 } }
        # Armor cannot be changed in a fight. The dummy lets go after ten quiet seconds.
        @{ Keys = @(); Observe = @{ name = 'calm'; cond = 'quiet'; seconds = 40; setup = 'the fight does not end' } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'dress'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F10'); Every = 700; Observe = @{ name = 'again'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F10'; setup = 'no dummy in range for the second half' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'heavy'; cond = 'wait'; wait = 46; seconds = 48 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The 25 points less to hit: twenty casts only show the order of size', 'Healing'
    Problem = {
        $bare = Step 'bare'; $dress = Step 'dress'
        $plain = if ($bare) { (Held 'sheet' $bare.To).F.armor }
        if ($bare -and (Held 'bag' $bare.To).F.i12422 -ne 1) { 'the plate is not in the bag' }
        elseif ($dress -and (Held 'sheet' $dress.To).F.armor -lt $plain + 500) { "the plate is not worn: armor $plain, then $((Held 'sheet' $dress.To).F.armor)" }
    }
    Judge = {
        $light = Step 'light'; $calm = Step 'calm'; $dress = Step 'dress'; $heavy = Step 'heavy'; $end = Step 'end'
        if (!$dress) { return }
        $was = (Held 'sheet' $light.From).F.firecrit; $is = (Held 'sheet' $dress.To).F.firecrit
        Check 'A fifth of the critical chance is left' $(if ($was -ge 100) { [math]::Abs($is / $was - 0.2) -le 0.03 }) "$($was / 100)%, then $($is / 100)%"
        if (!$end) { return }
        function Scorches([double] $from, [double] $to) { @(Lines 'log' 'SPELL_DAMAGE;spell=Scorch', 'by=Ironmage' | Where-Object { !$_.F.crit -and $_.At -gt $from -and $_.At -le $to } | ForEach-Object { $_.F.amount + $_.F.resisted }) }
        function Missed([double] $from, [double] $to) { @(Lines 'log' 'SPELL_MISSED;spell=Scorch', 'by=Ironmage' | Where-Object { $_.At -gt $from -and $_.At -le $to }).Count }
        $all = Scorches $light.From $calm.To; $less = Scorches $heavy.From $end.To
        $enough = $all.Count -ge 8 -and $less.Count -ge 8
        $a = ($all | Measure-Object -Average).Average; $b = ($less | Measure-Object -Average).Average
        # Scorch varies by a tenth to both sides, so eight of them can be some hundredths off.
        Check 'Scorch does three quarters of its damage' $(if ($enough) { [math]::Abs($b / $a - 0.75) -le 0.06 }) ('{0:0.0} from {1}, then {2:0.0} from {3}; missed {4}, then {5}' -f
            $a, ($all -join ' '), $b, ($less -join ' '), (Missed $light.From $calm.To), (Missed $heavy.From $end.To))
    }
}
