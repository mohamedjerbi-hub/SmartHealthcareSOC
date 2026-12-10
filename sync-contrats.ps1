$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$docsDir = Join-Path $root "docs"
$destDir = Join-Path $root "web-client\contrats"

New-Item -ItemType Directory -Force -Path $destDir | Out-Null

$files = @(
    "dossierPatient.wsdl",
    "dossier.xsd",
    "openapi.yaml",
    "schema.graphqls",
    "telemetrie.proto"
)

foreach ($f in $files) {
    $src = Join-Path $docsDir $f
    $dst = Join-Path $destDir $f
    if (Test-Path $src) {
        Copy-Item -Path $src -Destination $dst -Force
        Write-Host "Copie OK : $f -> web-client/contrats/$f"
    } else {
        Write-Warning "Fichier introuvable : $src"
    }
}
