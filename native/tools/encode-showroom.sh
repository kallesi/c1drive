#!/bin/sh
# Run from the repository root with the output directory from showroom.py.
set -eu
dest=native/app/src/main/assets/showroom
mkdir -p "$dest"
for model in C1 107 Aygo; do
    for doors in three five; do
        for layer in '' Floor; do
            name="$model$doors$layer"
            convert "$1/$name.png" -strip -quality 91 -define webp:method=6 "$dest/$name.webp"
        done
    done
done
