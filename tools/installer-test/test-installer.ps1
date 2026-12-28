# Comprueba que instalar, actualizar y desinstalar no borra archivos del usuario (issue #13).
# Instala de verdad: solo para GitHub Actions.
param(
  [Parameter(Mandatory)] [string] $Installer,
  [string] $Previous,
  [string] $PreviousFolder
)
$ErrorActionPreference = "Stop"
if (-not $env:CI) { throw "Solo se puede ejecutar en GitHub Actions: instala y desinstala VN Launcher." }

Add-Type -Namespace Win -Name Res -MemberDefinition @'
[DllImport("kernel32", CharSet=CharSet.Unicode)] public static extern IntPtr LoadLibraryEx(string f, IntPtr h, uint flags);
[DllImport("kernel32", CharSet=CharSet.Unicode)] public static extern IntPtr FindResource(IntPtr m, string name, IntPtr type);
[DllImport("kernel32")] public static extern uint SizeofResource(IntPtr m, IntPtr r);
[DllImport("kernel32")] public static extern IntPtr LoadResource(IntPtr m, IntPtr r);
[DllImport("kernel32")] public static extern IntPtr LockResource(IntPtr h);
'@

$work = Join-Path ([IO.Path]::GetTempPath()) "vn-installer-test"
New-Item -ItemType Directory $work -Force | Out-Null
$appFolder = "$env:LOCALAPPDATA\VN Launcher"
$folder = $PreviousFolder ? $PreviousFolder : $appFolder
$files = "mi-archivo.txt", "Mi novela\juego.exe", "Mi novela\save\1.sav", "app\mio.txt"
$script:failed = $false

# El .exe de jpackage no admite instalar en silencio: se saca el .msi que lleva dentro.
function Get-Msi($exe) {
  $module = [Win.Res]::LoadLibraryEx((Resolve-Path $exe).Path, [IntPtr]::Zero, 2)
  $resource = [Win.Res]::FindResource($module, "MSI", [IntPtr]10)
  if ($resource -eq [IntPtr]::Zero) { throw "$exe no lleva un .msi dentro." }
  $bytes = New-Object byte[] ([Win.Res]::SizeofResource($module, $resource))
  $data = [Win.Res]::LockResource([Win.Res]::LoadResource($module, $resource))
  [Runtime.InteropServices.Marshal]::Copy($data, $bytes, 0, $bytes.Length)
  $msi = Join-Path $work ([IO.Path]::GetFileNameWithoutExtension($exe) + ".msi")
  [IO.File]::WriteAllBytes($msi, $bytes)
  return $msi
}

function Invoke-Msi($what, $arguments) {
  $log = Join-Path $work "$what.log"
  $process = Start-Process msiexec -PassThru -ArgumentList "$arguments /qn /norestart /l*v `"$log`""
  $null = $process.Handle
  if (-not $process.WaitForExit(120000)) { Get-Content $log -Tail 30 | Out-Host; throw "«$what» no termina." }
  Write-Host "${what}: código $($process.ExitCode)"
  Select-String $log -Pattern "WixRemoveFoldersEx:|WixQuietExec:  \S|Return value 3" | Select-Object -First 15 |
    ForEach-Object { Write-Host "    $($_.Line)" }
  if ($process.ExitCode -ne 0) { $script:failed = $true }
}

function Get-Installed {
  $msi = New-Object -ComObject WindowsInstaller.Installer
  foreach ($code in $msi.RelatedProducts("{1EE7F435-83BE-4AC3-97CB-E248C39C94E8}")) {
    [pscustomobject]@{ Code = $code; Version = $msi.ProductInfo($code, "VersionString") }
  }
}

function Assert-Files($when) {
  $lost = @($files | Where-Object { -not (Test-Path (Join-Path $folder $_)) })
  Write-Host "  >> ${when}: quedan $($files.Count - $lost.Count) de $($files.Count) archivos del usuario; instalada: $(@(Get-Installed).Version -join ', ')"
  if ($lost) { Write-Host "     BORRADOS: $($lost -join ', ')"; $script:failed = $true }
}

foreach ($file in $files) { New-Item (Join-Path $folder $file) -Force -Value "x" | Out-Null }

if ($Previous) {
  Invoke-Msi "instalar la anterior" "/i `"$(Get-Msi $Previous)`" INSTALLDIR=`"$folder`""
  Assert-Files "anterior instalada"
}
Invoke-Msi "instalar" "/i `"$(Get-Msi $Installer)`""
Assert-Files "instalada"
$installed = @(Get-Installed)
if ($installed.Count -ne 1) { throw "Hay $($installed.Count) versiones instaladas, y tenía que haber una." }
if (-not (Test-Path "$appFolder\VN Launcher.exe")) { throw "La app no está en $appFolder." }

Invoke-Msi "desinstalar" "/x $($installed[0].Code)"
Assert-Files "desinstalada"
if (@(Get-Installed)) { throw "Sigue instalada." }

$left = @(Get-ChildItem $appFolder -Recurse -ErrorAction SilentlyContinue |
  Where-Object { $path = $_.FullName.Substring($appFolder.Length + 1); -not ($files | Where-Object { $_ -eq $path -or $_.StartsWith("$path\") }) })
Write-Host "Restos de la app en ${appFolder}: $($left.Count)"
if ($left) { $left | Select-Object -First 10 | ForEach-Object { Write-Host "    $($_.FullName)" }; $script:failed = $true }
if ($PreviousFolder) { Write-Host "Archivos de la versión anterior en ${folder}: $(@(Get-ChildItem $folder -Recurse -File).Count - $files.Count)" }

if ($script:failed) { throw "El instalador no pasa la prueba." }
Write-Host "Bien: no se ha borrado ningún archivo del usuario."
