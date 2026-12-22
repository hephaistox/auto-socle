#!/usr/bin/env bash
# Lance une commande qui télécharge, et la réessaie 30 puis 60 s plus tard si elle échoue (REQ-CHD-011).
for essai in 1 2 3; do
  "$@" && exit 0
  [ "$essai" = 3 ] && exit 1
  echo "::warning::« $* » a échoué, nouvel essai dans $((essai * 30)) s"
  sleep $((essai * 30))
done
