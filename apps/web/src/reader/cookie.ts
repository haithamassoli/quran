/**
 * Material's nine-sided cookie, which the listening screen gives a surah and the review of a recitation its number:
 * a circle of [radius] around the middle of a box 100 wide that swells and shrinks by [wave] nine times, as a path
 * that SVG and canvas both take. A negative wave turns it by half a lobe.
 */
export function cookie(radius: number, wave: number, lobes = 9) {
  const points: string[] = [];
  const steps = 360;
  for (let i = 0; i < steps; i++) {
    const angle = (i / steps) * Math.PI * 2;
    const reach = radius + wave * Math.cos(angle * lobes);
    const x = 50 + reach * Math.sin(angle);
    const y = 50 - reach * Math.cos(angle);
    points.push(`${i === 0 ? "M" : "L"}${x.toFixed(2)} ${y.toFixed(2)}`);
  }
  return `${points.join("")}Z`;
}
