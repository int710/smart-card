import { useLayoutEffect, useRef } from "react";
import { createPortal } from "react-dom";

export default function ModalShell({
  children,
  labelledBy,
  onClose,
  busy = false,
}) {
  const dialog = useRef(null);
  useLayoutEffect(() => {
    const node = dialog.current;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    // The browser owns focus containment and background inertness. No app-wide inert flag.
    if (!node.open) node.showModal();
    return () => {
      if (node.open) node.close();
      document.body.style.overflow = previousOverflow;
    };
  }, []);
  return createPortal(
    <dialog
      ref={dialog}
      className="locker-app secure-modal native-pin-modal"
      aria-labelledby={labelledBy}
      aria-modal="true"
      aria-busy={busy}
      onCancel={(event) => {
        event.preventDefault();
        if (!busy) onClose();
      }}
      onKeyDown={(event) => {
        if (event.key === "Escape") {
          event.preventDefault();
          event.stopPropagation();
          if (!busy) onClose();
        }
      }}
    >
      <div className="dlg">{children}</div>
    </dialog>,
    document.body,
  );
}
