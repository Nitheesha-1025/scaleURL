param(
    [string]$Codes = $env:SHORT_CODES
)

if ([string]::IsNullOrWhiteSpace($Codes)) {
    throw 'Set SHORT_CODES to the same comma-separated codes the miss test will use.'
}

foreach ($code in $Codes.Split(',')) {
    $trimmed = $code.Trim()
    if ($trimmed -notmatch '^[0-9A-Za-z]{6}$') {
        throw "Refusing to delete a Redis key for '$trimmed'. Codes must be 6 Base62 characters."
    }
    docker exec scaleurl-redis redis-cli DEL "url:$trimmed"
}
