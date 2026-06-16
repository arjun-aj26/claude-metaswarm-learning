#!/bin/bash
# Generates an RSA-4096 key pair for JWT RS256 signing.
# Private key stays on the auth server; public key goes into crm-backend.
# Usage: ./scripts/generate-jwt-keys.sh [output_dir]
set -euo pipefail

OUTPUT_DIR="${1:-src/main/resources/keys}"
mkdir -p "$OUTPUT_DIR"

PRIVATE_KEY="$OUTPUT_DIR/jwt-private.pem"
PUBLIC_KEY="$OUTPUT_DIR/jwt-public.pem"

echo "Generating RSA-4096 key pair..."
openssl genrsa -out "$PRIVATE_KEY" 4096
openssl rsa -in "$PRIVATE_KEY" -pubout -out "$PUBLIC_KEY"

chmod 600 "$PRIVATE_KEY"
chmod 644 "$PUBLIC_KEY"

echo ""
echo "Keys written to:"
echo "  Private: $PRIVATE_KEY  ← keep secret, used by auth server only"
echo "  Public:  $PUBLIC_KEY   ← commit to crm-backend resources"
echo ""
echo "IMPORTANT: Add $PRIVATE_KEY to .gitignore"
echo "           Never commit the private key."
