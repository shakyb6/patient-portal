import { api } from '../auth/api'
import { usePatientWrite } from './usePatientWrite'

export function FhirDownloadButton({ resource }: { resource: 'profile' | 'appointments' }) {
  const { pending, error, write } = usePatientWrite()
  const label = resource === 'profile' ? 'profile' : 'confirmed appointments'

  function download() {
    void write(
      async () => (await api.get<Blob>(`/patient/fhir/${resource}`, {
        responseType: 'blob',
        headers: { Accept: 'application/fhir+json' },
      })).data,
      (blob) => {
        const url = URL.createObjectURL(blob)
        const link = document.createElement('a')
        link.href = url
        link.download = `patient-${resource}.fhir.json`
        link.click()
        window.setTimeout(() => URL.revokeObjectURL(url), 0)
      },
    )
  }

  return (
    <div>
      <button type="button" className="btn btn-outline-secondary" disabled={pending} onClick={download}>
        {pending ? 'Downloading…' : `Download ${label} (FHIR JSON)`}
      </button>
      {error && <p className="text-danger small mb-0 mt-2" role="alert">{error}</p>}
    </div>
  )
}
