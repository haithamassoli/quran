import "./equalizer.css";

/** Three bars that rise and fall while the voice is heard; with reduced motion they stand at uneven heights. */
export function Equalizer() {
  return (
    <span className="listen-equalizer" aria-hidden="true">
      <span className="listen-bar" />
      <span className="listen-bar" />
      <span className="listen-bar" />
    </span>
  );
}
