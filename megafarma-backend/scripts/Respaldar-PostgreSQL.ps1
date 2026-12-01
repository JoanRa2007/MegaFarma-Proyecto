param(
    [Parameter(Mandatory = $true)]
    [string]$Carpeta
)

$ErrorActionPreference = 'Stop'
$contenedor = 'megafarma-db'
$marca = Get-Date -Format 'yyyyMMdd-HHmmss'
$sufijo = [guid]::NewGuid().ToString('N').Substring(0, 8)
$nombre = "megafarma-$marca-$sufijo.dump"
$temporal = "/tmp/$nombre"
$destino = Join-Path (New-Item -ItemType Directory -Path $Carpeta -Force).FullName $nombre
$parcial = "$destino.partial"

try {
    & docker exec $contenedor pg_dump -w -U megafarma -d megafarma -Fc -f $temporal
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL no pudo generar el respaldo.' }

    & docker cp "${contenedor}:$temporal" $parcial
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo copiar el respaldo.' }

    $archivo = [IO.File]::OpenRead($parcial)
    try {
        $cabecera = [byte[]]::new(5)
        if ($archivo.Read($cabecera, 0, 5) -ne 5 -or [Text.Encoding]::ASCII.GetString($cabecera) -ne 'PGDMP') {
            throw 'El archivo copiado no tiene el formato de PostgreSQL esperado.'
        }
    } finally {
        $archivo.Dispose()
    }

    Move-Item -LiteralPath $parcial -Destination $destino
    Write-Output $destino
} finally {
    & docker exec $contenedor rm -f -- $temporal 2>$null
    if (Test-Path -LiteralPath $parcial) { Remove-Item -LiteralPath $parcial }
}
