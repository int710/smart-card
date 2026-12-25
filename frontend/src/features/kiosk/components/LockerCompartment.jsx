import { pad2 } from "../../../core/formatters";

export default function LockerCompartment({
  id,
  size = "M",
  occupied = false,
  open = false,
  itemMotion = "",
  tone = "free",
  large = false,
}) {
  return (
    <div
      className={`locker-compartment ${large ? "large" : ""} ${open ? "is-open" : ""} tone-${tone}`}
      aria-hidden="true"
    >
      <div className="compartment-cavity">
        <div className="cavity-light" />
        <div className="cavity-shelf" />
        {(occupied || itemMotion) && (
          <div
            className={`locker-bag ${itemMotion ? `bag-${itemMotion}` : ""}`}
          >
            <svg viewBox="0 0 100 110" fill="none">
              <path
                d="M32 27v-9C32 8 68 8 68 18v9"
                stroke="#b57d3d"
                strokeWidth="7"
              />
              <path d="M16 29q34-12 68 0l7 66q-40 17-82 0z" fill="#d9a25d" />
              <path d="M17 30q32 14 66 0l3 19q-37 14-72 0z" fill="#edc58e" />
              <path d="M30 28v66M69 28v66" stroke="#ad7438" strokeWidth="6" />
              <rect
                x="37"
                y="65"
                width="27"
                height="23"
                rx="4"
                fill="#f1cf9e"
              />
              <path d="M43 74h15M43 79h9" stroke="#bd8b4b" strokeWidth="2" />
              <path d="M13 96q37 12 76 0" stroke="#a66c34" strokeWidth="4" />
            </svg>
          </div>
        )}
        <span className="cavity-state">{occupied ? "CÓ ĐỒ" : "TRỐNG"}</span>
      </div>
      <div className="compartment-door">
        <i className="compartment-led" />
        <div className="compartment-vents">
          <i />
          <i />
          <i />
        </div>
        <span className="compartment-number">{pad2(id)}</span>
        <span className="compartment-size">NGĂN {size}</span>
        <div className="compartment-lock">
          <i />
          <span />
        </div>
        <i className="door-hinge top" />
        <i className="door-hinge bottom" />
      </div>
    </div>
  );
}
