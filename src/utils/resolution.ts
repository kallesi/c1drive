// The resolve shader combines the four subpixels in a 2×2 block.
// Bound both the fill cost and individual texture dimensions on wide panels.
export function renderScale(width: number, height: number, quality: boolean) {
  if (!quality || width <= 0 || height <= 0) return 1
  return Math.max(
    1,
    Math.min(
      2,
      Math.sqrt(2200000 / (width * height)),
      3072 / Math.max(width, height),
    ),
  )
}
