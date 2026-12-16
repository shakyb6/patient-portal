import { cloneElement, isValidElement, useRef, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { usePatientResource } from '../patient/usePatientResource'
import { usesTriage, visitTypes } from './appointmentRequests'
import type {
  AppointmentRequest, ClinicalContext, Consent, DraftFields, Intake, Preferences, ValidationError, VisitType,
} from './appointmentRequests'

const emptyIntake: Intake = { visitType: null, reasonForVisit: null, symptoms: null, symptomDuration: null }
const emptyClinicalContext: ClinicalContext = {
  age: null, pregnant: null, chronicConditions: null, takingMedication: null, currentMedications: null, allergies: null,
}
type TimeWindow = Pick<Preferences, 'preferredStartTime' | 'preferredEndTime'>
const emptyTimeWindow: TimeWindow = { preferredStartTime: null, preferredEndTime: null }
const emptyPreferences: Preferences = {
  preferredDoctorId: null, preferredFacilityId: null, preferredDate: null, ...emptyTimeWindow,
}
const emptyConsent: Consent = { automatedTriageAccepted: null, informationConfirmed: null }

const timePresets = {
  any: { label: 'Any time (9:00 AM–5:00 PM)', preferredStartTime: '09:00', preferredEndTime: '17:00' },
  morning: { label: 'Morning (9:00 AM–noon)', preferredStartTime: '09:00', preferredEndTime: '12:00' },
  afternoon: { label: 'Afternoon (noon–5:00 PM)', preferredStartTime: '12:00', preferredEndTime: '17:00' },
}

type TimePreference = keyof typeof timePresets | 'custom' | ''

function savedTimePreference(preferences: Preferences | null): TimePreference {
  const start = preferences?.preferredStartTime?.replace(/^(\d{2}:\d{2}):00(?:\.0+)?$/, '$1')
  const end = preferences?.preferredEndTime?.replace(/^(\d{2}:\d{2}):00(?:\.0+)?$/, '$1')
  if (!start && !end) return ''

  const preset = (Object.keys(timePresets) as (keyof typeof timePresets)[]).find((option) => {
    const { preferredStartTime, preferredEndTime } = timePresets[option]
    return preferredStartTime === start && preferredEndTime === end
  })
  return preset ?? 'custom'
}

function Field({ id, label, error, children }: { id: string; label: string; error?: string; children: ReactNode }) {
  const [edited, setEdited] = useState(false)
  const message = edited ? undefined : error
  const errorId = `${id}-correction`
  const control = message && isValidElement<{ 'aria-describedby'?: string; 'aria-invalid'?: boolean }>(children)
    ? cloneElement(children, {
      'aria-invalid': true,
      'aria-describedby': [children.props['aria-describedby'], errorId].filter(Boolean).join(' '),
    })
    : children
  return (
    <div onChange={message ? () => setEdited(true) : undefined}>
      <label htmlFor={id} className="form-label">{label}</label>
      {control}
      {message && <p id={errorId} className="small text-danger mt-1 mb-0">{message}</p>}
    </div>
  )
}

type DoctorOption = { doctorId: string; fullName: string; specialization: string | null }
type FacilityOption = { facilityId: string; name: string }

function ResourcePreference<T>({ id, label, anyLabel, path, value, option, onChange }: {
  id: string
  label: string
  anyLabel: string
  path: string
  value: string | null
  option: (resource: T) => { id: string; label: string }
  onChange: (id: string | null) => void
}) {
  const { data, error, loading, retry } = usePatientResource<T[]>(path)
  const options = (data ?? []).map(option)
  const missing = value !== null && !options.some((resource) => resource.id === value)
  return (
    <Field id={id} label={label}>
      <select id={id} className="form-select" value={value ?? ''} disabled={loading || Boolean(error)}
        aria-describedby={`${id}-status`} onChange={(event) => onChange(event.target.value || null)}>
        <option value="">{anyLabel}</option>
        {missing && <option value={value} disabled>{data ? 'Saved preference (unavailable)' : 'Saved preference'}</option>}
        {options.map((resource) => <option key={resource.id} value={resource.id}>{resource.label}</option>)}
      </select>
      <div id={`${id}-status`} className="small mt-1">
        {loading && <span role="status">Loading options…</span>}
        {error && <><span role="status">Options could not load. </span>
          <button type="button" className="btn btn-link btn-sm p-0" onClick={retry}>Retry {label.toLowerCase()}</button></>}
      </div>
    </Field>
  )
}

function BooleanField({ id, label, value, error, onChange }: {
  id: string
  label: string
  value: boolean | null
  error?: string
  onChange: (value: boolean | null) => void
}) {
  return (
    <Field id={id} label={label} error={error}>
      <select id={id} className="form-select" value={value === null ? '' : String(value)}
        onChange={(event) => onChange(event.target.value === '' ? null : event.target.value === 'true')}>
        <option value="">Unanswered</option>
        <option value="true">Yes</option>
        <option value="false">No</option>
      </select>
    </Field>
  )
}

function ClinicalListField({ id, label, values, onChange }: {
  id: string
  label: string
  values: string[] | null
  onChange: (values: string[] | null) => void
}) {
  const [text, setText] = useState(() => (values ?? []).join('\n'))
  const explicitlyEmpty = values?.length === 0

  return (
    <Field id={id} label={label}>
      <textarea id={id} className="form-control" rows={2} value={text}
        aria-describedby={`${id}-help`} disabled={explicitlyEmpty} onChange={(event) => {
          const text = event.target.value
          const items = text.split('\n').map((item) => item.trim()).filter(Boolean)
          setText(text)
          onChange(items.length ? items : null)
        }} />
      <div id={`${id}-help`} className="form-text">Enter one item per line.</div>
      <div className="form-check mt-2">
        <input id={`${id}-none`} className="form-check-input" type="checkbox" checked={explicitlyEmpty}
          onChange={(event) => {
            setText('')
            onChange(event.target.checked ? [] : null)
          }} />
        <label htmlFor={`${id}-none`} className="form-check-label">No {label.toLowerCase()}</label>
      </div>
    </Field>
  )
}

export function EmergencyGuidance({ message }: { message?: string }) {
  if (message) return <p role="alert" className="alert alert-danger">{message}</p>
  return <p className="alert alert-warning mb-0">If you need emergency care, seek emergency assistance now. Do not wait for a portal appointment.</p>
}

export function AppointmentDraftForm({ request, busy, corrections, onSave }: {
  request: AppointmentRequest
  busy: boolean
  corrections: ValidationError[]
  onSave: (draft: DraftFields, submit: boolean) => void
}) {
  const [draft, setDraft] = useState<DraftFields>(() => ({
    intake: request.intake,
    clinicalContext: request.clinicalContext,
    preferences: request.preferences,
    resourceRequirements: request.resourceRequirements,
    triageConsent: request.triageConsent,
  }))
  const [timePreference, setTimePreference] = useState(() => savedTimePreference(request.preferences))
  const customTime = useRef<TimeWindow | null>(null)

  const intake = draft.intake ?? emptyIntake
  const clinical = draft.clinicalContext ?? emptyClinicalContext
  const preferences = draft.preferences ?? emptyPreferences
  const consent = draft.triageConsent ?? emptyConsent
  const symptomBased = usesTriage(intake.visitType)
  const correction = (field: string) => corrections.find((item) => item.field === field)?.message
  const clinicalFields = (
    <div className="row g-3">
      <div className="col-md-8">
        <Field id="symptoms" label="Symptoms" error={correction('symptoms')}>
          <textarea id="symptoms" className="form-control" rows={2} value={intake.symptoms ?? ''}
            onChange={(event) => changeIntake({ symptoms: event.target.value || null })} />
        </Field>
      </div>
      <div className="col-md-4">
        <Field id="symptomDuration" label="Symptom duration" error={correction('symptomDuration')}>
          <input id="symptomDuration" className="form-control" value={intake.symptomDuration ?? ''}
            onChange={(event) => changeIntake({ symptomDuration: event.target.value || null })} />
        </Field>
      </div>
      <div className="col-md-4">
        <Field id="age" label="Age" error={correction('age')}>
          <input id="age" className="form-control" type="number" min={0} max={2147483647} step={1}
            value={clinical.age ?? ''} onChange={(event) => changeClinical({
              age: event.target.value === '' ? null : event.target.valueAsNumber,
            })} />
        </Field>
      </div>
      <div className="col-md-4">
        <BooleanField id="pregnant" label="Pregnant" value={clinical.pregnant} error={correction('pregnant')}
          onChange={(pregnant) => changeClinical({ pregnant })} />
      </div>
      <div className="col-md-4">
        <BooleanField id="takingMedication" label="Currently taking medication" value={clinical.takingMedication}
          error={correction('takingMedication')}
          onChange={(takingMedication) => changeClinical({ takingMedication })} />
      </div>
      <div className="col-md-4">
        <ClinicalListField id="chronicConditions" label="Chronic conditions" values={clinical.chronicConditions}
          onChange={(chronicConditions) => changeClinical({ chronicConditions })} />
      </div>
      <div className="col-md-4">
        <ClinicalListField id="currentMedications" label="Current medications" values={clinical.currentMedications}
          onChange={(currentMedications) => changeClinical({ currentMedications })} />
      </div>
      <div className="col-md-4">
        <ClinicalListField id="allergies" label="Allergies" values={clinical.allergies}
          onChange={(allergies) => changeClinical({ allergies })} />
      </div>
    </div>
  )

  function changeIntake(change: Partial<Intake>) {
    setDraft((current) => ({ ...current, intake: { ...(current.intake ?? emptyIntake), ...change } }))
  }

  function changeClinical(change: Partial<ClinicalContext>) {
    setDraft((current) => ({ ...current, clinicalContext: { ...(current.clinicalContext ?? emptyClinicalContext), ...change } }))
  }

  function changePreferences(change: Partial<Preferences>) {
    setDraft((current) => ({ ...current, preferences: { ...(current.preferences ?? emptyPreferences), ...change } }))
  }

  function chooseTimePreference(option: TimePreference) {
    if (timePreference === 'custom') {
      const { preferredStartTime, preferredEndTime } = preferences
      customTime.current = { preferredStartTime, preferredEndTime }
    }

    setTimePreference(option)
    if (option === 'custom') {
      if (customTime.current) changePreferences(customTime.current)
    } else {
      const { preferredStartTime, preferredEndTime } = option ? timePresets[option] : emptyTimeWindow
      changePreferences({ preferredStartTime, preferredEndTime })
    }
  }

  function changeConsent(change: Partial<Consent>) {
    setDraft((current) => ({ ...current, triageConsent: { ...(current.triageConsent ?? emptyConsent), ...change } }))
  }

  function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const submit = (event.nativeEvent as SubmitEvent).submitter?.getAttribute('value') === 'submit'
    const triageConsent = symptomBased || draft.triageConsent === null
      ? draft.triageConsent
      : { ...draft.triageConsent, automatedTriageAccepted: null }
    onSave({ ...draft, triageConsent }, submit)
  }

  return (
    <form onSubmit={save} aria-busy={busy}>
      <fieldset disabled={busy} className="d-grid gap-4">
        <section aria-labelledby="visit-title" className="portal-section">
          <h2 id="visit-title" className="h5 mb-3">Visit details</h2>
          <div className="row g-3">
            <div className="col-md-4">
              <Field id="visitType" label="Visit type" error={correction('visitType')}>
                <select id="visitType" className="form-select" value={intake.visitType ?? ''}
                  onChange={(event) => changeIntake({ visitType: (event.target.value as VisitType) || null })}>
                  <option value="">Select a visit type</option>
                  {Object.entries(visitTypes).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
              </Field>
            </div>
            <div className="col-md-8">
              <Field id="reasonForVisit" label="Reason for your visit" error={correction('reasonForVisit')}>
                <textarea id="reasonForVisit" className="form-control" rows={2} value={intake.reasonForVisit ?? ''}
                  onChange={(event) => changeIntake({ reasonForVisit: event.target.value || null })} />
              </Field>
            </div>
          </div>
        </section>
        {symptomBased && <EmergencyGuidance />}
        {symptomBased ? (
          <section aria-labelledby="clinical-title" className="portal-section">
            <h2 id="clinical-title" className="h5 mb-2">Clinical information</h2>
            <p className="text-body-secondary">Provide your age and medication status before submitting.</p>
            {clinicalFields}
          </section>
        ) : (
          <details open={Boolean(request.clinicalContext || request.intake?.symptoms || request.intake?.symptomDuration)}
            className="portal-section">
            <summary className="fw-semibold">Symptoms and clinical information (optional)</summary>
            <div className="mt-3">{clinicalFields}</div>
          </details>
        )}
        <section aria-labelledby="preferences-title" className="portal-section">
          <h2 id="preferences-title" className="h5 mb-2">Preferred appointment time</h2>
          <p className="text-body-secondary" id="preferredTime-help">
            Use clinic-local time. For same-day requests, choose a time window that starts in the future.
          </p>
          <div className="row g-3">
            <div className="col-sm-6">
              <Field id="preferredDate" label="Preferred date" error={correction('preferredDate')}>
                <input id="preferredDate" className="form-control" type="date" value={preferences.preferredDate ?? ''}
                  onChange={(event) => changePreferences({ preferredDate: event.target.value || null })} />
              </Field>
            </div>
            <div className="col-sm-6">
              <Field id="preferredTime" label="Preferred time window">
                <select id="preferredTime" className="form-select py-2" value={timePreference} aria-describedby="preferredTime-help"
                  onChange={(event) => chooseTimePreference(event.target.value as TimePreference)}>
                  <option value="">Select a time window</option>
                  {Object.entries(timePresets).map(([value, { label }]) => <option key={value} value={value}>{label}</option>)}
                  <option value="custom">Custom time</option>
                </select>
              </Field>
            </div>
            {timePreference === 'custom' && (
              <>
                <div className="col-sm-6">
                  <Field id="preferredStartTime" label="Available from" error={correction('preferredStartTime')}>
                    <input id="preferredStartTime" className="form-control" type="time"
                      value={preferences.preferredStartTime?.slice(0, 5) ?? ''}
                      onChange={(event) => changePreferences({ preferredStartTime: event.target.value || null })} />
                  </Field>
                </div>
                <div className="col-sm-6">
                  <Field id="preferredEndTime" label="Available to" error={correction('preferredEndTime')}>
                    <input id="preferredEndTime" className="form-control" type="time"
                      value={preferences.preferredEndTime?.slice(0, 5) ?? ''}
                      onChange={(event) => changePreferences({ preferredEndTime: event.target.value || null })} />
                  </Field>
                </div>
              </>
            )}
          </div>
        </section>
        <section aria-labelledby="resource-preferences-title" className="portal-section">
          <h2 id="resource-preferences-title" className="h5 mb-2">Care preferences</h2>
          <p className="text-body-secondary">The clinic proposes an appointment based on availability.</p>
          <div className="row g-3">
            <div className="col-sm-6">
              <ResourcePreference<FacilityOption> id="preferredFacilityId" label="Preferred facility"
                path="/patient/facilities" anyLabel="Any available facility" value={preferences.preferredFacilityId}
                option={(facility) => ({ id: facility.facilityId, label: facility.name })}
                onChange={(preferredFacilityId) => changePreferences({ preferredFacilityId })} />
            </div>
            {(symptomBased || intake.visitType === 'PROCEDURE') && (
              <div className="col-sm-6">
                <ResourcePreference<DoctorOption> id="preferredDoctorId" label="Preferred doctor"
                  path="/patient/doctors" anyLabel="Any available doctor" value={preferences.preferredDoctorId}
                  option={(doctor) => ({
                    id: doctor.doctorId, label: `${doctor.fullName} — ${doctor.specialization ?? 'Specialization not listed'}`,
                  })}
                  onChange={(preferredDoctorId) => changePreferences({ preferredDoctorId })} />
              </div>
            )}
          </div>
        </section>
        <section aria-labelledby="confirmation-title" className="portal-section">
          <h2 id="confirmation-title" className="h5 mb-3">Confirmation and consent</h2>
          <div className="form-check">
            <input id="informationConfirmed" className="form-check-input" type="checkbox"
              checked={consent.informationConfirmed === true}
              onChange={(event) => changeConsent({ informationConfirmed: event.target.checked })} />
            <label htmlFor="informationConfirmed" className="form-check-label">
              I confirm the information in this request is accurate.
            </label>
          </div>
          {symptomBased && (
            <div className="mt-3">
              <BooleanField id="automatedTriageAccepted" label="Do you consent to automated urgency assessment?"
                value={consent.automatedTriageAccepted} error={correction('automatedTriageAccepted')}
                onChange={(automatedTriageAccepted) => changeConsent({ automatedTriageAccepted })} />
            </div>
          )}
        </section>
        <div className="d-grid d-sm-flex flex-wrap gap-2">
          <button className="btn btn-outline-secondary" type="submit" value="save">Save draft</button>
          <button className="btn btn-primary" type="submit" value="submit">Submit request</button>
        </div>
      </fieldset>
    </form>
  )
}
