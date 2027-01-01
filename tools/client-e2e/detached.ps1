# Starts a program outside the job of whoever runs this script. The Claude app puts all it starts in one Windows job, and
# an update of that app ends the job: on 1 January 2027 auth and world went with it. Start-Process stays inside the job.
# Windows starts this one, so it gets the PATH of the user and not the one of Git Bash, whose libstdc++-6.dll keeps
# tbcnav.dll from loading, and none of the JAVA_TOOL_OPTIONS of the tests.
function StartDetached([string] $command, [string] $folder, [int] $show = 7) { # 7: minimized, without taking the focus
    $window = New-CimInstance -ClassName Win32_ProcessStartup -ClientOnly -Property @{ ShowWindow = [uint16] $show }
    $made = Invoke-CimMethod -ClassName Win32_Process -MethodName Create -Arguments @{
        CommandLine = $command; CurrentDirectory = $folder; ProcessStartupInformation = $window }
    if ($made.ReturnValue -ne 0) { throw "Windows did not start it (code $($made.ReturnValue)): $command" }
    $made.ProcessId
}

function InJob([int] $id) {
    if (!('ClientE2E.Job' -as [type])) {
        Add-Type -Namespace ClientE2E -Name Job -MemberDefinition '[DllImport("kernel32.dll")] public static extern bool IsProcessInJob(System.IntPtr process, System.IntPtr job, out bool result);'
    }
    $in = $false
    if (![ClientE2E.Job]::IsProcessInJob((Get-Process -Id $id).Handle, [IntPtr]::Zero, [ref] $in)) { throw "Windows does not tell about process $id." }
    $in
}
