# 6.433 Two companions travel along with the Hearthstone on the same continent; the one that was told to stay still stays there.
@{
    Account = 'tester25'; Character = 'Hearther'; NeedsCommit = 'ab723313'
    Seconds = 210
    Patience = 40
    Casts = $false # an item: CMSG_USE_ITEM
    Helpers = @{ F2 = '/say .companion summon Porter'; F3 = '/say .companion summon Pathmate'; F4 = '/target Porter'; F5 = '/target Pathmate'; F6 = '/use Hearthstone'; F7 = "/run SendAddonMessage('CompanionBar','Action;1;3;0','WHISPER',UnitName('player'))" }
    Watch = @{ cast = $true; chat = $true; inside = $true; near = $true; position = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'first'; cond = 'chat'; text = 'Companion summoned'; seconds = 40; setup = 'Porter was not summoned' } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'second'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'Pathmate was not summoned' } }
        @{ Keys = @('F7'); Every = 2000; Observe = @{ name = 'told'; cond = 'wait'; wait = 2.5; seconds = 4 } }
    ) + @(& (Join-Path $PSScriptRoot '..\travel-home.ps1') | Where-Object { $_.Observe.name -ne 'stay' })
    NotProven = 'A companion that stands out of sight', 'The faces beside the own window; see the pictures'
    Problem = { if ($timeouts -contains 'home' -and !@(Lines 'cast' 'succeeded;spell=Hearthstone').Count) { 'the stone was not used: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') } }
    Judge = { & (& (Join-Path $PSScriptRoot '..\travel-home.ps1') -Checks) }
}
