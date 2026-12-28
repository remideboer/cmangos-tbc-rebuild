# 6.369 A mage of level 40 learns War Caster for 1 gold and then casts with a shield. After 6.361, once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester17'; Character = 'Shieldmage'; NeedsCommit = 'e1ab3526'; Setting = 'FreeEquipment.Enable'
    Seconds = 110
    Patience = 30
    Helpers = TalkKeys 'Jennea Cannon' @{ F2 = '/run ClientE2E_Choose("I am interested in mage training.")'; F3 = '/run ClientE2E_Learn("War Caster")'; F4 = '/equip Worn Wooden Shield' }
    Watch = @{ money = $true; off = $true; cast = $true; known = @('War Caster') }
    Steps = @(
        TalkTo 'Jennea Cannon' 'trainer' '' 'F2'
        LookFor 'list' 3
        PressOnce 'F3' 'learn' 4
        PressOnce 'F4' 'shield' 4
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'cast'; cond = 'cast'; spell = 'Frost Armor'; seconds = 12 } }
    )
    NotProven = $ClickNotTested, 'Another spell than Frost Armor'
    Problem = {
        $list = Step 'list'; $shield = Step 'shield'
        if ($list -and (Row 'trainer' $list.To 'War Caster').kind -eq 'used') { 'the mage knows War Caster already: only a new start of the world takes it away' }
        elseif ($shield -and (Held 'off' $shield.To).F.item -ne 2362) { 'the shield is not worn' }
    }
    Judge = {
        $list = Step 'list'; $learn = Step 'learn'; $cast = Step 'cast'
        if (!$list) { return }
        $row = Row 'trainer' $list.To 'War Caster'
        Check 'War Caster is in the list and can be learned' ($row -and $row.kind -eq 'available') "$($row.kind)"
        Check 'It asks for level 40' ($row -and $row.level -eq 40) "$($row.level)"
        if (!$learn) { return }
        $paid = Paid $learn.From $learn.To
        # The trainers of Stormwind ask 5 percent less from somebody who is Friendly.
        Check 'It costs 1 gold' ($row -and $paid -eq $row.cost -and $paid -ge 8000 -and $paid -le 10000) "$paid copper, the list said $($row.cost)"
        Check 'War Caster is in the spellbook' (("$((Held 'known' $learn.To).F.names)" -split '/') -contains 'War Caster') "$((Held 'known' $learn.To).Text)"
        if ($cast) { Check 'Frost Armor works with the shield' $cast.Met (@(Lines 'error' | Where-Object At -ge $cast.From | ForEach-Object Text) -join ', ') }
    }
}
