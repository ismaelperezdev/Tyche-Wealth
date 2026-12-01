import { useEffect, useId, useRef } from "react";
import type { HttpApiError } from "../api/HttpApiError";

interface ErrorDialogProps {
  open: boolean;
  onContinue: () => void;
  actionLabel?: string;
  error?: HttpApiError | null;
  dismissible?: boolean;
}

const SERVER_ERROR_DESCRIPTION =
  "Something went wrong on our end. Please try again later.";
const GENERIC_ERROR_DESCRIPTION =
  "An unexpected error occurred. Please try again.";

export default function ErrorDialog({
  open,
  onContinue,
  actionLabel = "Reload page",
  error,
  dismissible = false,
}: ErrorDialogProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  const descriptionId = useId();
  const isServerError = error !== null && error !== undefined && error.status >= 500;
  const description = isServerError
    ? SERVER_ERROR_DESCRIPTION
    : error?.body.description ?? GENERIC_ERROR_DESCRIPTION;
  const technicalReference = isServerError
    ? undefined
    : [error?.body.type, error?.body.code].filter(Boolean).join(" · ");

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
      aria-labelledby={titleId}
      aria-describedby={descriptionId}
      className="error-dialog"
      onCancel={(event) => {
        event.preventDefault();
        if (dismissible) onContinue();
      }}
      ref={dialogRef}
    >
      <img className="error-dialog-image" src="/imagen-tyche-error.png" alt="" />
      <p className="dialog-eyebrow">TYCHE WEALTH</p>
      <h2 id={titleId}>Something went wrong</h2>
      <p className="dialog-description" id={descriptionId}>
        {description}
      </p>
      {technicalReference && (
        <p className="dialog-reference" aria-label="Technical reference">
          {technicalReference}
        </p>
      )}
      <button autoFocus className="continue-button" onClick={onContinue}>
        {actionLabel}
      </button>
    </dialog>
  );
}
