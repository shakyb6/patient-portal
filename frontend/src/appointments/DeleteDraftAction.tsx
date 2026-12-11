import { useEffect, useId, useRef, useState } from 'react'

export function DeleteDraftAction({ busy, warnAboutEdits = false, onDelete }: {
  busy: boolean
  warnAboutEdits?: boolean
  onDelete: () => Promise<void>
}) {
  const [open, setOpen] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const confirmationId = useId()
  const trigger = useRef<HTMLButtonElement>(null)
  const keep = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    if (open) keep.current?.focus()
  }, [open])

  function close() {
    setOpen(false)
    trigger.current?.focus()
  }

  async function confirm() {
    if (busy || deleting) return
    setDeleting(true)
    try {
      await onDelete()
    } finally {
      setDeleting(false)
      close()
    }
  }

  return (
    <>
      <button ref={trigger} type="button" className="btn btn-outline-danger" disabled={busy}
        aria-expanded={open} aria-controls={open ? confirmationId : undefined} onClick={() => setOpen(true)}>
        Delete draft
      </button>
      {open && (
        <fieldset id={confirmationId} className="border rounded-3 mt-2 p-3" disabled={busy || deleting}>
          <legend className="h6">Permanently delete this draft?</legend>
          {warnAboutEdits && <p>Any unsaved changes will be lost.</p>}
          <div className="d-flex flex-wrap gap-2">
            <button ref={keep} type="button" className="btn btn-outline-secondary" onClick={close}>Keep draft</button>
            <button type="button" className="btn btn-danger" onClick={() => void confirm()}>
              {deleting ? 'Deleting draft…' : 'Confirm deletion'}
            </button>
          </div>
        </fieldset>
      )}
    </>
  )
}
