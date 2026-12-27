# 6.368 With free equipment a mage that knows War Caster casts with a shield. The feat has its name from the client patch.
@{
    Account = 'tester17'; Character = 'Warcaster'; NeedsCommit = 'b028676b'; Setting = 'FreeEquipment.Enable'
    Seconds = 60
    Patience = 30
    Helpers = @{ F4 = '/equip Worn Wooden Shield' }
    Watch = @{ off = $true; cast = $true; known = @('War Caster') }
    Steps = @(
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'shield'; cond = 'wait'; wait = 16; seconds = 20 } }
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'cast'; cond = 'cast'; spell = 'Frost Armor'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The ten points less to hit', 'The icon and the text of War Caster'
    Problem = { $shield = Step 'shield'; if ($shield -and (Held 'off' $shield.To).F.item -ne 2362) { 'the shield is not worn (6.358)' } }
    Judge = {
        $cast = Step 'cast'
        Check 'War Caster is in the book' $(if (Lines 'known') { (Last (Lines 'known')).F.names -eq 'War Caster' }) "$((Last (Lines 'known')).F.names)"
        if (!$cast) { return }
        $said = @(Lines 'error' | Where-Object { $_.At -ge $cast.From -and $_.At -le $cast.To } | ForEach-Object Text | Select-Object -Unique)
        # Not cast and nothing said: the key may not have arrived.
        Check 'Frost Armor works with the shield' $(if ($cast.Met) { (Held 'off' $cast.To).F.item -eq 2362 } elseif ($said.Count) { $false }) ($said -join ', ')
    }
}
