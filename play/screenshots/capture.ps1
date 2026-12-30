<#
.SYNOPSIS
  Takes the Play listing's screenshots on one of the rig's emulator profiles.

.DESCRIPTION
  Two screens, the same on every profile:

    <profile>-1-chrome.png    the pad over Chrome, on page.html, with a phrase selected
    <profile>-2-launcher.png  the app's own screen, with the pad docked

  The profile's emulator must be up, with the debug APK installed and Chrome's first run already
  clicked through (with the service off, because the pad covers its buttons). See play/README.md.

  With -Demo it records the demo instead of taking the shots: one word long-pressed, then → char
  four times and ⇥ word twice, with the touches shown.

    <profile>-demo.mp4        the recording, played -DemoSpeed times faster
    <profile>-demo.gif        the same, scaled down for the README (needs ffmpeg)

  page.html is served from this folder over `adb reverse`, because the guest has no network.
#>
[CmdletBinding()]
param(
    [ValidateSet('rig', 'handset', 'tablet7', 'tablet10')]
    [string] $RigProfile = 'tablet7',

    [int] $Port = 8766,

    # The host port forwarded to Chrome's DevTools socket while the page is measured.
    [int] $DevToolsPort = 9333,

    # Record the demo video and GIF instead of taking the two screenshots.
    [switch] $Demo,

    # The demo plays this many times faster than it was recorded: a press that takes 2 s or more on a
    # loaded emulator takes 0.6 to 1.5 s on the phone.
    [double] $DemoSpeed = 3
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

$here = $PSScriptRoot
$rig = $here | Split-Path -Parent | Split-Path -Parent | Join-Path -ChildPath 'scripts\rig.ps1'
$ports = @{ rig = 5570; handset = 5572; tablet7 = 5574; tablet10 = 5576 }
$serial = "emulator-$($ports[$RigProfile])"
$appId = 'dev.mnaoumov.selectionpad'
$service = "$appId/$appId.AscAccessibilityService"

function Invoke-Adb {
    $out = & adb -s $serial @args
    if ($LASTEXITCODE -ne 0) { throw "adb $($args -join ' ') failed: $out" }
    $out
}

function Invoke-PadPress([string] $Button, [string] $Direction) {
    # One press at a time: a press takes seconds, and a touch on the pad while it runs stops it.
    $pattern = "$Direction -> "
    $done = @(Invoke-Adb logcat -d -s ASC | Select-String -Pattern $pattern).Count
    & $rig press $Button -RigProfile $RigProfile | Out-Null
    $deadline = (Get-Date).AddSeconds(60)
    while (@(Invoke-Adb logcat -d -s ASC | Select-String -Pattern $pattern).Count -le $done) {
        if ((Get-Date) -gt $deadline) { throw "A press of '$Button' did not finish within 60 s." }
        Start-Sleep -Milliseconds 500
    }
}

function Wait-Focus([string] $Pattern, [int] $Seconds = 180) {
    $deadline = (Get-Date).AddSeconds($Seconds)
    while ((Get-Date) -lt $deadline) {
        $focus = (Invoke-Adb shell 'dumpsys window | grep mCurrentFocus') -join ' '
        if ($focus -match $Pattern) { return }
        if ($focus -match 'Not Responding') {
            Write-Host -Object "An ANR dialog has the focus ($focus); answering Wait."
            Invoke-Adb shell input keyevent KEYCODE_ENTER | Out-Null
        } elseif ($focus -match 'ComponentSystemUIDialog') {
            # The app offers its Quick Settings tile once, on the first launch after the service has
            # run; Back answers SystemUI's dialog with "Don't add tile".
            Write-Host -Object "SystemUI's dialog has the focus ($focus); answering Back."
            Invoke-Adb shell input keyevent KEYCODE_BACK | Out-Null
        }
        Start-Sleep -Seconds 3
    }
    throw "Nothing matching '$Pattern' took the focus within $Seconds s."
}

function Set-Service([bool] $On) {
    $list = "$(Invoke-Adb shell settings get secure enabled_accessibility_services)".Trim()
    $others = @($list -split ':' | Where-Object { $_ -and $_ -ne 'null' -and $_ -notlike "$appId/*" })
    # @() because an `if` that yields an empty array yields $null, which has no Count under StrictMode.
    $new = @(if ($On) { $others + $service } else { $others })
    $value = if ($new.Count -gt 0) { $new -join ':' } else { '""' }
    Invoke-Adb shell settings put secure enabled_accessibility_services $value | Out-Null
    Invoke-Adb shell settings put secure accessibility_enabled $(if ($On) { 1 } else { 0 }) | Out-Null
}

# The page server, unless one is already answering.
$server = $null
try {
    $null = Invoke-WebRequest -Uri "http://127.0.0.1:$Port/page.html" -TimeoutSec 3
} catch {
    $script = $here | Join-Path -ChildPath 'serve.ps1'
    $server = Start-Process -FilePath 'pwsh' -ArgumentList @('-NoProfile', '-File', $script, '-Root', $here, '-Port', "$Port") -WindowStyle Hidden -PassThru
    Start-Sleep -Seconds 3
}

function Set-DemoMode([bool] $On) {
    # SystemUI's demo mode: a fixed clock, a full battery and no notification icons in the shots.
    if (-not $On) {
        Invoke-Adb shell am broadcast -a com.android.systemui.demo -e command exit | Out-Null
        return
    }
    Invoke-Adb shell settings put global sysui_demo_allowed 1 | Out-Null
    foreach ($extras in @(
        @('-e', 'command', 'enter'),
        @('-e', 'command', 'clock', '-e', 'hhmm', '1200'),
        @('-e', 'command', 'battery', '-e', 'level', '100', '-e', 'plugged', 'false'),
        @('-e', 'command', 'network', '-e', 'wifi', 'show', '-e', 'level', '4'),
        @('-e', 'command', 'network', '-e', 'mobile', 'hide'),
        # The guests run in airplane mode (docs/agents/emulator-profiles.md).
        @('-e', 'command', 'network', '-e', 'airplane', 'hide'),
        @('-e', 'command', 'notifications', '-e', 'visible', 'false')
    )) {
        Invoke-Adb shell am broadcast -a com.android.systemui.demo @extras | Out-Null
    }
}

function Get-WordRect([string] $Word, [string] $Paragraph) {
    # The first line box of $Word inside the <p> that starts with $Paragraph, in CSS px from the
    # viewport's top left, plus devicePixelRatio, read through Chrome's DevTools socket.
    Invoke-Adb forward "tcp:$DevToolsPort" localabstract:chrome_devtools_remote | Out-Null
    try {
        $pages = Invoke-RestMethod -Uri "http://127.0.0.1:$DevToolsPort/json" -TimeoutSec 10
        $target = @($pages | Where-Object -FilterScript { $_.type -eq 'page' -and $_.url -like '*/page.html' })
        if ($target.Count -ne 1) { throw "Expected one page.html tab over DevTools, found $($target.Count)." }
        $expression = @"
(() => {
  const p = [...document.querySelectorAll('p')].find((e) => e.textContent.startsWith('$Paragraph'));
  const node = [...p.childNodes].find((n) => n.nodeType === 3 && n.data.includes('$Word'));
  const range = document.createRange();
  const at = node.data.indexOf('$Word');
  range.setStart(node, at);
  range.setEnd(node, at + '$Word'.length);
  const r = range.getClientRects()[0];
  return JSON.stringify({ left: r.left, top: r.top, right: r.right, bottom: r.bottom, dpr: devicePixelRatio });
})()
"@
        # Bounded, because a page whose renderer has crashed ("Aw, Snap!") takes the request and never answers.
        $timeout = [Threading.CancellationTokenSource]::new([TimeSpan]::FromSeconds(30))
        $socket = [System.Net.WebSockets.ClientWebSocket]::new()
        $socket.ConnectAsync([uri] $target[0].webSocketDebuggerUrl, $timeout.Token).Wait()
        $request = @{ id = 1; method = 'Runtime.evaluate'; params = @{ expression = $expression; returnByValue = $true } } | ConvertTo-Json -Depth 4 -Compress
        $bytes = [Text.Encoding]::UTF8.GetBytes($request)
        $socket.SendAsync([ArraySegment[byte]]::new($bytes), 'Text', $true, $timeout.Token).Wait()
        $buffer = [byte[]]::new(65536)
        $text = ''
        do {
            $received = $socket.ReceiveAsync([ArraySegment[byte]]::new($buffer), $timeout.Token).Result
            $text += [Text.Encoding]::UTF8.GetString($buffer, 0, $received.Count)
        } while (-not $received.EndOfMessage)
        $socket.Dispose()
        $result = ($text | ConvertFrom-Json).result
        if ($result.PSObject.Properties.Name -contains 'exceptionDetails') { throw "The page could not measure '$Word': $($result.exceptionDetails.text)" }
        return ($result.result.value | ConvertFrom-Json)
    } finally {
        Invoke-Adb forward --remove "tcp:$DevToolsPort" | Out-Null
    }
}

try {
    if ($RigProfile -eq 'handset') {
        # Play takes no phone screenshot taller than 2:1, and the phone's own 1272x2772 is. Cutting the
        # shot would cut Chrome's toolbar or the pad, so the guest lays itself out in 2:1 instead.
        Invoke-Adb shell wm size 1272x2544 | Out-Null
        Start-Sleep -Seconds 4
    }
    Set-DemoMode -On $true
    Invoke-Adb reverse "tcp:$Port" "tcp:$Port" | Out-Null

    # The page is located with the service off: a uiautomator dump unbinds every accessibility
    # service, and the pad would cover Chrome's own first-run prompts if there were any.
    Set-Service -On $false
    Invoke-Adb shell am force-stop com.android.chrome | Out-Null
    Invoke-Adb shell am start -a android.intent.action.VIEW -d "http://127.0.0.1:$Port/page.html" -p com.android.chrome | Out-Null
    Wait-Focus -Pattern 'ChromeTabbedActivity'
    Start-Sleep -Seconds 8

    # Every run opens a new tab, and the tablet's tab strip is in the shot. The page's tab is the
    # newest, the last in the strip, so select the first with Ctrl+1 and close it with Ctrl+W until
    # the toolbar's tab count says one is left.
    foreach ($try in 1..20) {
        Invoke-Adb shell uiautomator dump /sdcard/listing-dump.xml | Out-Null
        $tabs = [regex]::Match(((Invoke-Adb exec-out cat /sdcard/listing-dump.xml) -join ''), 'See (\d+) tabs')
        if (-not $tabs.Success -or [int] $tabs.Groups[1].Value -le 1) { break }
        Invoke-Adb shell input keycombination KEYCODE_CTRL_LEFT KEYCODE_1 | Out-Null
        Start-Sleep -Seconds 1
        Invoke-Adb shell input keycombination KEYCODE_CTRL_LEFT KEYCODE_W | Out-Null
        Start-Sleep -Seconds 2
    }

    # The word to long-press, "under" in the second paragraph, is measured by the page itself over
    # Chrome's DevTools socket: Chrome often leaves its web content out of a uiautomator dump
    # (tablet10, 2026-11-18, six dumps over 24 s). The page's top on screen is the bottom of
    # Chrome's toolbar, which the dump always has.
    $xml = (Invoke-Adb exec-out cat /sdcard/listing-dump.xml) -join ''
    $toolbar = [regex]::Match($xml, 'resource-id="com\.android\.chrome:id/control_container"[^>]*?bounds="\[\d+,\d+\]\[\d+,(\d+)\]"')
    if (-not $toolbar.Success) { throw 'Chrome''s toolbar (control_container) is not in the dump.' }
    $word = Get-WordRect -Word 'under' -Paragraph 'A selection handle sits'
    $x = [int] (($word.left + $word.right) / 2 * $word.dpr)
    $y = [int] ([int] $toolbar.Groups[1].Value + ($word.top + $word.bottom) / 2 * $word.dpr)

    Set-Service -On $true
    & $rig pad -RigProfile $RigProfile | Out-Null
    Wait-Focus -Pattern 'ChromeTabbedActivity'

    if ($Demo) {
        $remote = '/sdcard/listing-demo.mp4'
        $mp4 = $here | Join-Path -ChildPath "$RigProfile-demo.mp4"
        $raw = [IO.Path]::GetTempPath() | Join-Path -ChildPath "$RigProfile-demo-raw.mp4"
        # Half the screen's own shape: with no --size, an encoder that refuses the full size falls
        # back to a letterboxed 720x1280.
        # The last line is the override, when there is one.
        $size = [regex]::Match(@(Invoke-Adb shell wm size | Where-Object { $_ })[-1], '(\d+)x(\d+)')
        $width = [int] [Math]::Floor([int] $size.Groups[1].Value / 4) * 2
        $height = [int] [Math]::Floor([int] $size.Groups[2].Value / 4) * 2
        Invoke-Adb shell settings put system show_touches 1 | Out-Null
        try {
            $recorder = Start-Process -FilePath 'adb' -ArgumentList @('-s', $serial, 'shell', 'screenrecord', '--size', "${width}x${height}", '--bit-rate', '8000000', '--time-limit', '170', $remote) -WindowStyle Hidden -PassThru
            Start-Sleep -Seconds 3
            Invoke-Adb shell input swipe $x $y $x $y 900 | Out-Null
            Start-Sleep -Seconds 2
            foreach ($press in 1..4) { Invoke-PadPress -Button '→/char' -Direction 'CHAR_RIGHT'; Start-Sleep -Milliseconds 500 }
            foreach ($press in 1..2) { Invoke-PadPress -Button '⇥/word' -Direction 'WORD_RIGHT'; Start-Sleep -Milliseconds 500 }
            Start-Sleep -Seconds 2
            # SIGINT makes screenrecord finish the file; a kill leaves it without its index.
            Invoke-Adb shell pkill -2 screenrecord | Out-Null
            if (-not $recorder.WaitForExit(30000)) { throw 'screenrecord did not finish within 30 s.' }
        } finally {
            Invoke-Adb shell settings put system show_touches 0 | Out-Null
        }
        Invoke-Adb pull $remote $raw | Out-Null
        Invoke-Adb shell rm $remote | Out-Null
        # A constant frame rate, because screenrecord writes a frame only when the screen changes. For
        # the same reason the still end of the demo gets no time of its own, so its last frame is held.
        & ffmpeg -y -loglevel error -i $raw -vf "setpts=PTS/$DemoSpeed,fps=30,tpad=stop_mode=clone:stop_duration=1.5" -c:v libx264 -crf 23 -pix_fmt yuv420p -movflags +faststart -an $mp4
        if ($LASTEXITCODE -ne 0) { throw 'ffmpeg could not write the MP4.' }
        & ffmpeg -y -loglevel error -i $mp4 -vf 'fps=10,scale=480:-2:flags=lanczos,split[a][b];[a]palettegen=max_colors=64[p];[b][p]paletteuse=dither=none' ([IO.Path]::ChangeExtension($mp4, '.gif'))
        if ($LASTEXITCODE -ne 0) { throw 'ffmpeg could not write the GIF.' }
        Remove-Item -LiteralPath $raw
        return
    }

    Invoke-Adb shell input swipe $x $y $x $y 900 | Out-Null
    Start-Sleep -Seconds 3
    foreach ($press in 1..2) { Invoke-PadPress -Button '⇥/word' -Direction 'WORD_RIGHT' }
    Start-Sleep -Seconds 2
    & $rig shot ($here | Join-Path -ChildPath "$RigProfile-1-chrome.png") -RigProfile $RigProfile

    Invoke-Adb shell am start -n "$appId/.MainActivity" | Out-Null
    Wait-Focus -Pattern 'MainActivity'
    Start-Sleep -Seconds 4
    & $rig shot ($here | Join-Path -ChildPath "$RigProfile-2-launcher.png") -RigProfile $RigProfile
} finally {
    Set-DemoMode -On $false
    if ($RigProfile -eq 'handset') { Invoke-Adb shell wm size reset | Out-Null }
    if ($server) { Stop-Process -Id $server.Id -ErrorAction SilentlyContinue }
}
