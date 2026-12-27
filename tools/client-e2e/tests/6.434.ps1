# 6.434 Two companions travel along with the Hearthstone to another continent, and the bar of the first one works there.
@{
    Account = 'tester25'; Character = 'Voyager'; NeedsCommit = 'ab723313'
    Seconds = 230
    Patience = 40
    Casts = $false # an item: CMSG_USE_ITEM
    Helpers = @{ F2 = '/say .companion summon Porter'; F3 = '/say .companion summon Pathmate'; F4 = '/target Porter'; F5 = '/target Pathmate'; F6 = '/use Hearthstone'; F7 = "/run SendAddonMessage('CompanionBar','Action;1;3;0','WHISPER',UnitName('player'))" }
    Watch = @{ cast = $true; chat = $true; inside = $true; near = $true; position = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'first'; cond = 'chat'; text = 'Companion summoned'; seconds = 40; setup = 'Porter was not summoned' } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'second'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'Pathmate was not summoned' } }
    ) + @(& (Join-Path $PSScriptRoot '..\travel-home.ps1'))
    NotProven = 'Their buffs and roles', 'The faces beside the own window; see the pictures'
    Problem = { if ($timeouts -contains 'home' -and !@(Lines 'cast' 'succeeded;spell=Hearthstone').Count) { 'the stone was not used: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') } }
    Judge = { & (& (Join-Path $PSScriptRoot '..\travel-home.ps1') -Checks) }
}
