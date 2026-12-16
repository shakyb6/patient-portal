import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { EmptyState, PageHeading, StatusBadge } from '../components/PortalUi'
import { PatientResourceStatus } from './PatientResourceStatus'
import { RecordField, RecordRow } from './PatientRecordFields'
import { formText, formatInstant, insuranceLabels, patientPaths, recordPath, submitInsurance } from './patientResources'
import type { InsuranceDetails, InsuranceSummary } from './patientResources'
import { usePatientResource } from './usePatientResource'
import { usePatientWrite } from './usePatientWrite'

function InsuranceForm({ close, onCreated }: { close: () => void; onCreated: (id: string) => void }) {
  const { pending, error, write } = usePatientWrite()
  const firstField = useRef<HTMLInputElement>(null)

  useEffect(() => firstField.current?.focus(), [])

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    void write(() => submitInsurance({
      insurerName: formText(form, 'insurerName'),
      memberNumber: formText(form, 'memberNumber'),
      groupNumber: formText(form, 'groupNumber') || null,
    }), (saved) => onCreated(saved.insuranceId))
  }

  return (
    <form className="portal-section mb-4" onSubmit={submit} aria-busy={pending} autoComplete="off">
      <fieldset disabled={pending}>
        <legend className="h5 mb-3">New insurance submission</legend>
        {error && <p className="alert alert-danger" role="alert">{error}</p>}
        <div className="row g-3">
          <div className="col-md-6">
            <label htmlFor="insurerName" className="form-label">Insurer name</label>
            <input ref={firstField} className="form-control" id="insurerName" name="insurerName"
              maxLength={120} pattern={'.*\\S.*'} required />
          </div>
          <div className="col-md-6">
            <label htmlFor="memberNumber" className="form-label">Member number</label>
            <input className="form-control" id="memberNumber" name="memberNumber" maxLength={64} pattern={'.*\\S.*'} required />
          </div>
          <div className="col-md-6">
            <label htmlFor="groupNumber" className="form-label">Group number (optional)</label>
            <input className="form-control" id="groupNumber" name="groupNumber" maxLength={64} />
          </div>
        </div>
        <div className="d-grid d-sm-flex gap-2 mt-3">
          <button className="btn btn-primary" type="submit">{pending ? 'Submitting…' : 'Submit insurance'}</button>
          <button className="btn btn-outline-secondary" type="button" onClick={close}>Cancel</button>
        </div>
      </fieldset>
    </form>
  )
}

export function PatientInsurancePage() {
  const { state } = useLocation()
  const navigate = useNavigate()
  const [showForm, setShowForm] = useState(state?.startSubmission === true)
  const resource = usePatientResource<InsuranceSummary[]>(patientPaths.insurance)

  return (
    <>
      <PageHeading title="Insurance" actions={!showForm && (
        <button className="btn btn-primary" type="button" onClick={() => setShowForm(true)}>New submission</button>
      )} />
      {showForm && <InsuranceForm close={() => setShowForm(false)} onCreated={(id) =>
        void navigate(recordPath(patientPaths.insurance, id), { state: { submitted: true } })} />}
      <PatientResourceStatus {...resource} />
      {resource.data?.length === 0 && <EmptyState title="You have no insurance submissions yet." />}
      {!!resource.data?.length && (
        <ul className="list-group list-group-flush">
          {resource.data.map((item) => (
            <RecordRow key={item.insuranceId} title={item.insurerName} to={recordPath(patientPaths.insurance, item.insuranceId)}>
              <div className="d-flex align-items-center flex-wrap gap-2">
                <StatusBadge tone={item.status === 'VERIFIED' ? 'success' : item.status === 'REJECTED' ? 'danger' : 'attention'}>
                  {insuranceLabels[item.status]}
                </StatusBadge>
                <span className="text-body-secondary">Submitted {formatInstant(item.submittedAt)}</span>
              </div>
            </RecordRow>
          ))}
        </ul>
      )}
    </>
  )
}

export function PatientInsuranceDetailPage() {
  const { id = '' } = useParams()
  const { state } = useLocation()
  const resource = usePatientResource<InsuranceDetails>(recordPath(patientPaths.insurance, id))
  const insurance = resource.data

  return (
    <>
      <Link to={patientPaths.insurance}>Back to insurance</Link>
      <h1 className="mt-3">Insurance details</h1>
      {state?.submitted && insurance && <p role="status" className="alert alert-success">Insurance submitted.</p>}
      <PatientResourceStatus {...resource} />
      {insurance && (
        <>
          <dl className="mb-0">
            <RecordField label="Insurer">{insurance.insurerName}</RecordField>
            <RecordField label="Status">{insuranceLabels[insurance.status]}</RecordField>
            <RecordField label="Member number">{insurance.memberNumber}</RecordField>
            <RecordField label="Group number">{insurance.groupNumber ?? 'Not provided'}</RecordField>
            <RecordField label="Submitted">{formatInstant(insurance.submittedAt)}</RecordField>
            {insurance.reviewedAt && <RecordField label="Reviewed">{formatInstant(insurance.reviewedAt)}</RecordField>}
            {insurance.rejectionReason && <RecordField label="Rejection reason">{insurance.rejectionReason}</RecordField>}
          </dl>
          {insurance.status === 'REJECTED' && (
            <Link className="btn btn-primary" state={{ startSubmission: true }} to={patientPaths.insurance}>Submit updated insurance</Link>
          )}
        </>
      )}
    </>
  )
}
