param(
    [datetime]$ReleaseDate = (Get-Date),
    [switch]$Preview
)

$ErrorActionPreference = 'Stop'
$path = Join-Path $PSScriptRoot 'app/build.gradle'
$source = [IO.File]::ReadAllText($path)
$version = [regex]::Match($source, "versionName '(\d{4}\.\d{2}\.\d{2})\.(\d{3})'")
$code = [regex]::Match($source, 'versionCode (\d+)')
if (!$version.Success -or !$code.Success) { throw 'Expected a dated version and Android version code.' }
$date = $ReleaseDate.ToString('yyyy.MM.dd', [Globalization.CultureInfo]::InvariantCulture)
$previous = $version.Groups[1].Value
if ($date -lt $previous) { throw 'Release date precedes the last release.' }
$number = if ($date -eq $previous) { 1 + [int]$version.Groups[2].Value } else { 1 }
if ($number -gt 999) { throw 'Daily release limit reached.' }
$name = '{0}.{1:000}' -f $date, $number
$nextCode = 1 + [int]$code.Groups[1].Value
if (!$Preview) {
    $source = $source.Replace($version.Value, "versionName '$name'").Replace($code.Value, "versionCode $nextCode")
    [IO.File]::WriteAllText($path, $source, [Text.UTF8Encoding]::new($false))
}
Write-Output "$name (build $nextCode)"
