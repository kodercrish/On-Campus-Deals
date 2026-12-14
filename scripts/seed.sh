#!/bin/bash
# Fills a running local stack with sample data: three users, some listings, one chat.
# Needs the whole stack up and auth running with AUTH_PROVIDER=dev. Run: bash scripts/seed.sh
# Listings are posted through the gateway, so ML moderation applies if the ML service is on.

GATEWAY="${GATEWAY:-http://localhost:8080}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
JSON='Content-Type: application/json'

login() {   # login <name>: signs in as <name>@campus.dev and keeps the cookie in $TMP/<name>.jar
  curl -s -o /dev/null -L -c "$TMP/$1.jar" "$GATEWAY/api/auth/login?hint=$1@campus.dev"
  if ! grep -q session "$TMP/$1.jar"; then
    echo "Could not sign in as $1. Is the gateway at $GATEWAY running, and auth started with AUTH_PROVIDER=dev?" >&2
    exit 1
  fi
}

post_listing() {   # post_listing <user> <title> <description> <price> <category> <condition>
  curl -s -b "$TMP/$1.jar" -H "$JSON" \
    -d "{\"title\":\"$2\",\"description\":\"$3\",\"price\":$4,\"category\":\"$5\",\"condition\":\"$6\"}" \
    "$GATEWAY/api/listings" | sed -n 's/.*"id":"\([^"]*\)".*/\1/p'
}

for user in asha ben carol; do login $user; done
echo "signed in as asha, ben and carol"

post_listing asha "Engineering Physics textbook" "Second edition, no markings. Can pick up from the hostel." 350 BOOKS USED > /dev/null
post_listing asha "Hero Sprint cycle" "Used for a year, 21 gears. New tyres last month." 2800 CYCLES USED > /dev/null
post_listing asha "Desk lamp LED" "Bright, three brightness levels. Barely used." 220 ELECTRONICS LIKE_NEW > /dev/null
post_listing ben "Scientific calculator" "Casio fx-991, works perfectly." 650 ELECTRONICS USED > /dev/null
post_listing ben "Study table" "Sturdy, with a drawer. Pick up from the hostel." 1400 FURNITURE USED > /dev/null
post_listing ben "Cricket bat" "English willow, used for one season." 1800 SPORTS LIKE_NEW > /dev/null
post_listing carol "Data Structures and Algorithms book" "Good condition, some highlighting." 400 BOOKS USED > /dev/null
post_listing carol "Hoodie" "Size M, worn twice." 500 CLOTHING LIKE_NEW > /dev/null
post_listing carol "Notebook pack" "Five notebooks, unopened." 120 STATIONERY NEW > /dev/null

# a chat: ben asks asha about her cycle
CYCLE=$(curl -s -b "$TMP/ben.jar" "$GATEWAY/api/listings?q=Hero" | sed -n 's/.*"items":\[{"id":"\([^"]*\)".*/\1/p')
if [ -n "$CYCLE" ]; then
  CHAT=$(curl -s -b "$TMP/ben.jar" -H "$JSON" -d "{\"listingId\":\"$CYCLE\"}" "$GATEWAY/api/chats" | sed -n 's/.*"id":"\([^"]*\)".*/\1/p')
  curl -s -o /dev/null -b "$TMP/ben.jar" -H "$JSON" -d '{"text":"Hi! Is the cycle still available?"}' "$GATEWAY/api/chats/$CHAT/messages"
  curl -s -o /dev/null -b "$TMP/asha.jar" -H "$JSON" -d '{"text":"Yes it is. You can see it near the hostel gate at 6."}' "$GATEWAY/api/chats/$CHAT/messages"
fi

echo "done: 9 listings and one chat. Sign in at $GATEWAY as asha@campus.dev, ben@campus.dev or carol@campus.dev."
