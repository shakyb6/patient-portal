import { Link, useParams } from 'react-router-dom'
import { clinicDate } from '../appointments/appointmentDisplay'
import { RecordField, RecordRow } from './PatientRecordFields'
import { PatientResourceStatus } from './PatientResourceStatus'
import { billAmount, patientPaths, recordPath } from './patientResources'
import type { Bill } from './patientResources'
import { usePatientResource } from './usePatientResource'

export function PatientBillsPage() {
  const resource = usePatientResource<Bill[]>(patientPaths.bills)

  return (
    <>
      <h1>Bills</h1>
      <PatientResourceStatus {...resource} />
      {resource.data?.length === 0 && <p className="text-body-secondary">You have no bills.</p>}
      {!!resource.data?.length && (
        <ul className="list-group list-group-flush">
          {resource.data.map((bill) => (
            <RecordRow key={bill.billId} title={bill.reference} to={recordPath(patientPaths.bills, bill.billId)}>
              <p className="mb-1 text-break">{bill.description}</p>
              <p className="mb-0 text-break"><strong>{billAmount(bill)}</strong> · {clinicDate(bill.issuedOn)}</p>
            </RecordRow>
          ))}
        </ul>
      )}
    </>
  )
}

export function PatientBillDetailPage() {
  const { id = '' } = useParams()
  const resource = usePatientResource<Bill>(recordPath(patientPaths.bills, id))
  const bill = resource.data

  return (
    <>
      <Link to={patientPaths.bills}>Back to bills</Link>
      <h1 className="mt-3">Bill details</h1>
      <PatientResourceStatus {...resource} />
      {bill && (
        <dl className="mb-0">
          <RecordField label="Reference">{bill.reference}</RecordField>
          <RecordField label="Issued">{clinicDate(bill.issuedOn)}</RecordField>
          <RecordField label="Description">{bill.description}</RecordField>
          <RecordField label="Amount due">{billAmount(bill)}</RecordField>
        </dl>
      )}
    </>
  )
}
