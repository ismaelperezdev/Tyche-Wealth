import { useEffect, useId, useRef } from "react";

interface SuccessDialogProps {
  open: boolean;
  onContinue: () => void;
  title: string;
  description: string;
  actionLabel?: string;
  imageSrc?: string;
  dismissible?: boolean;
}

export default function SuccessDialog({
  open,
  onContinue,
  title,
  description,
  actionLabel = "Continue",
  imageSrc = "/tyche-success-scale.png",
  dismissible = true,
}: SuccessDialogProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  const descriptionId = useId();

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;

    if (open && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  return (
    <dialog
      aria-describedby={descriptionId}
      aria-labelledby={titleId}
      className="success-dialog"
      onCancel={(event) => {
        event.preventDefault();
        if (dismissible) onContinue();
      }}
      ref={dialogRef}
    >
      <img className="success-dialog-image" src={imageSrc} alt="" />
      <p className="success-dialog-eyebrow">TYCHE WEALTH</p>
      <h2 id={titleId}>{title}</h2>
      <p className="success-dialog-description" id={descriptionId}>
        {description}
      </p>
      <button autoFocus className="success-dialog-button" onClick={onContinue} type="button">
        {actionLabel}
      </button>
    </dialog>
  );
}
