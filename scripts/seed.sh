#!/bin/bash
# Fills a running local stack with sample data. See scripts/seed/seed.py for what it creates.
# Run: bash scripts/seed.sh            (add --reset to remove the sample listings and start over)
cd "$(dirname "$0")/seed" && python seed.py "$@"
