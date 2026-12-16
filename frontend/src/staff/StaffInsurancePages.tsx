import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { appointmentHttpStatus } from '../appointments/appointmentRequests'
import { EmptyState, PageHeading, StatusBadge } from '../components/PortalUi'
import { RecordField, RecordRow } from '../patient/PatientRecordFields'
import { PatientResourceStatus } from '../patient/PatientResourceStatus'
import { formatInstant, formText, insuranceLabels } from '../patient/patientResources'
import type { InsuranceDetails, InsuranceSummary } from '../patient/patientResources'
import { usePatientResource } from '../patient/usePatientResource'
import { usePatientWrite } from '../patient/usePatientWrite'
import { recordInsuranceDecision, staffPageSize, staffPaths, staffRecordPath } from './staffResources'
import type { StaffPage } from './staffResources'
import { StaffPagination } from './StaffPagination'

export function StaffInsurancePage() {
  const [page, setPage] = useState(0)
  const queue = usePatientResource<StaffPage<InsuranceSummary>>(`${staffPaths.insurance}?page=${page}&size=${staffPageSize}`)
  return (
    <section className="portal-surface">
      <PageHeading title="Insurance review" />
      <PatientResourceStatus {...queue} />
      {queue.data && (
        <>
          {queue.data.items.length === 0 && <EmptyState title="No pending insurance submissions on this page." />}
          {queue.data.items.length > 0 && (
            <ul className="list-group list-group-flush">
              {queue.data.items.map((item) => (
                <RecordRow key={item.insuranceId} title={item.insurerName} to={staffRecordPath(staffPaths.insurance, item.insuranceId)}>
                  <span>Submitted {formatInstant(item.submittedAt)}</span>
                </RecordRow>
              ))}
            </ul>
          )}
          <StaffPagination {...queue.data} changePage={setPage} />
        </>
      )}
    </section>
  )
}

export function StaffInsuranceDetailPage() {
  const { id = '' } = useParams()
  const path = staffRecordPath(staffPaths.insurance, id)
  return <InsuranceDetail key={path} path={path} />
}

function InsuranceDetail({ path }: { path: string }) {
  const detail = usePatientResource<InsuranceDetails & { patientId: string }>(path)
  const { pending, error, write } = usePatientWrite()
  const [decision, setDecision] = useState<'VERIFIED' | 'REJECTED' | ''>('')
  const [reasonError, setReasonError] = useState('')
  const [notice, setNotice] = useState('')
  const submission = detail.data

  function review(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!decision || pending || submission?.status !== 'PENDING_REVIEW') return
    const reason = decision === 'REJECTED' ? formText(new FormData(event.currentTarget), 'reason') : undefined
    if (decision === 'REJECTED' && !reason) {
      setReasonError('Enter a rejection reason.')
      return
    }
    setNotice('')
    void write(() => recordInsuranceDecision(path, decision, reason), () => {
      setDecision('')
      setNotice('Insurance decision saved.')
      detail.retry()
    }, (failure) => {
      const status = appointmentHttpStatus(failure)
      if (status === 409 || status === undefined || status >= 500) {
        setDecision('')
        detail.retry()
      }
    })
  }

  return (
    <article className="portal-surface">
      <Link className="d-inline-block mb-3" to={staffPaths.insurance}>Back to insurance review</Link>
      <PageHeading title="Insurance submission" actions={submission && (
        <StatusBadge tone={submission.status === 'VERIFIED' ? 'success' : submission.status === 'REJECTED' ? 'danger' : 'attention'}>
          {insuranceLabels[submission.status]}
        </StatusBadge>
      )} />
      {error && <p className="alert alert-danger" role="alert">{error}</p>}
      {notice && <p className="alert alert-success" role="status">{notice}</p>}
      <PatientResourceStatus {...detail} />
      {submission && (
        <>
          <dl className="row g-3">
            <div className="col-sm-6"><RecordField label="Insurer">{submission.insurerName}</RecordField></div>
            <div className="col-sm-6"><RecordField label="Patient ID">{submission.patientId}</RecordField></div>
            <div className="col-sm-6"><RecordField label="Member number">{submission.memberNumber}</RecordField></div>
            <div className="col-sm-6"><RecordField label="Group number">{submission.groupNumber ?? 'Not provided'}</RecordField></div>
            <div className="col-sm-6"><RecordField label="Submitted">{formatInstant(submission.submittedAt)}</RecordField></div>
            {submission.reviewedAt && <div className="col-sm-6"><RecordField label="Reviewed">{formatInstant(submission.reviewedAt)}</RecordField></div>}
            {submission.rejectionReason && <div className="col-12"><RecordField label="Rejection reason">{submission.rejectionReason}</RecordField></div>}
          </dl>
          {submission.status === 'PENDING_REVIEW' && (
            <form onSubmit={review} className="portal-section" aria-busy={pending} autoComplete="off">
              <fieldset disabled={pending}>
                <legend className="h5">Verification decision</legend>
                <p>Verify the coverage with the insurer before recording a decision.</p>
                <label className="form-label" htmlFor="insurance-decision">Decision</label>
                <select className="form-select mb-3" id="insurance-decision" value={decision}
                  onChange={(event) => {
                    setDecision(event.target.value as typeof decision)
                    setReasonError('')
                  }} required>
                  <option value="">Choose a decision</option>
                  <option value="VERIFIED">Verified</option>
                  <option value="REJECTED">Rejected</option>
                </select>
                {decision === 'REJECTED' && (
                  <div className="mb-3">
                    <label htmlFor="insurance-reason" className="form-label">Rejection reason (visible to the patient)</label>
                    <textarea className="form-control" id="insurance-reason" name="reason" rows={3} maxLength={250}
                      required onChange={() => setReasonError('')} />
                    {reasonError && <p className="text-danger" role="alert">{reasonError}</p>}
                  </div>
                )}
                <button className="btn btn-primary" type="submit" disabled={!decision}>
                  {pending ? 'Saving decision…' : 'Record decision'}
                </button>
              </fieldset>
            </form>
          )}
        </>
      )}
    </article>
  )
}
