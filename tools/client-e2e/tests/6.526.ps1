# 6.526 Buttons moved or taken off the action bar stay so after a journey to another continent (D-109).
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester38'; Character = 'Rearranger'; NeedsCommit = '763a1094'
    Seconds = 120
    Patience = 30
    Casts = $false # an item: CMSG_USE_ITEM
    PacketsUntil = 'CMSG_SET_ACTION_BUTTON'
    Helpers = @{ F4 = '/run PickupAction(2) PlaceAction(8) ClearCursor() PickupAction(3) ClearCursor()'; F6 = '/use Hearthstone' }
    Watch = @{ buttons = $true; cast = $true; inside = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        PressOnce 'F4' 'move' 2
        @{ Keys = @('F6'); Every = 16000; Observe = @{ name = 'home'; cond = 'zone'; zone = 'Elwynn Forest'; seconds = 75; setup = 'the stone did not bring me home' } }
        LookFor 'arrive' 5
    )
    NotProven = 'Dragging with the mouse; the script calls what the drag calls', 'Other ways to another map, such as a ship, a portal or an instance'
    Problem = {
        $load = Step 'load'; $move = Step 'move'
        if ($load -and (Held 'buttons' $load.To).F.names -ne '1:Shadow Bolt/2:Demon Skin/3:Immolate/4:Corruption/5:Curse of Weakness/6:Life Tap') { "the start bar of Rearranger is another one: $((Held 'buttons' $load.To).Text)" }
        elseif ($move -and (Held 'buttons' $move.To).F.names -ne '1:Shadow Bolt/4:Corruption/5:Curse of Weakness/6:Life Tap/8:Demon Skin') { "the buttons were not moved: $((Held 'buttons' $move.To).Text)" }
    }
    Judge = {
        $home1 = Step 'home'; $arrive = Step 'arrive'
        if (!$home1 -or !$home1.Met -or !$arrive) { return }
        $names = (Held 'buttons' $arrive.To).F.names; $slots = @($names -split '/')
        Check 'The moved button stays in its new place' ($slots -contains '8:Demon Skin' -and $slots -notcontains '2:Demon Skin') $names
        Check 'The button that I took off stays away' (!@($slots | Where-Object { $_ -like '3:*' }).Count) $names
        Check 'The other buttons are where they were' (!@('1:Shadow Bolt', '4:Corruption', '5:Curse of Weakness', '6:Life Tap' | Where-Object { $slots -notcontains $_ }).Count) $names
    }
}
