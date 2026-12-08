docker exec scaleurl-postgres psql -U scaleurl_user -d scaleurl -t -A -c "SELECT short_code FROM urls ORDER BY id"
