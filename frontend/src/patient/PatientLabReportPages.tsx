import { Link, useParams } from 'react-router-dom'
import { clinicDate } from '../appointments/appointmentDisplay'
import { RecordField, RecordRow } from './PatientRecordFields'
import { PatientResourceStatus } from './PatientResourceStatus'
import { patientPaths, recordPath } from './patientResources'
import type { LabReport, LabReportSummary } from './patientResources'
import { usePatientResource } from './usePatientResource'

export function PatientLabReportsPage() {
  const resource = usePatientResource<LabReportSummary[]>(patientPaths.labReports)

  return (
    <>
      <h1>Lab reports</h1>
      <PatientResourceStatus {...resource} />
      {resource.data?.length === 0 && <p className="text-body-secondary">You have no lab reports.</p>}
      {!!resource.data?.length && (
        <ul className="list-group list-group-flush">
          {resource.data.map((report) => (
            <RecordRow key={report.reportId} title={report.title} to={recordPath(patientPaths.labReports, report.reportId)}>
              <span className="text-body-secondary text-break">{report.reference} · {clinicDate(report.reportedOn)}</span>
            </RecordRow>
          ))}
        </ul>
      )}
    </>
  )
}

export function PatientLabReportDetailPage() {
  const { id = '' } = useParams()
  const resource = usePatientResource<LabReport>(recordPath(patientPaths.labReports, id))
  const report = resource.data

  return (
    <>
      <Link to={patientPaths.labReports}>Back to lab reports</Link>
      <h1 className="mt-3">Lab report details</h1>
      <PatientResourceStatus {...resource} />
      {report && (
        <>
          <h2 className="h5 text-break">{report.title}</h2>
          <dl>
            <RecordField label="Reference">{report.reference}</RecordField>
            <RecordField label="Reported">{clinicDate(report.reportedOn)}</RecordField>
          </dl>
          <h2 className="h5">Results</h2>
          <div className="border rounded-3 p-3 text-break" style={{ whiteSpace: 'pre-wrap' }}>{report.resultText}</div>
        </>
      )}
    </>
  )
}
