import { useState } from 'react'
import { PageHeading } from '../components/PortalUi'
import type { FormEvent } from 'react'
import { formText, patientPaths, updateContact } from './patientResources'
import type { PatientProfile } from './patientResources'
import { PatientResourceStatus } from './PatientResourceStatus'
import { FhirDownloadButton } from './FhirDownloadButton'
import { usePatientResource } from './usePatientResource'
import { usePatientWrite } from './usePatientWrite'

function ContactInput({ name, label, value, optional = false, phone = false }: {
  name: string
  label: string
  value?: string | null
  optional?: boolean
  phone?: boolean
}) {
  return (
    <div className="col-md-6">
      <label htmlFor={name} className="form-label">{label}</label>
      <input id={name} name={name} className="form-control" defaultValue={value ?? ''} required={!optional}
        type={phone ? 'tel' : 'text'} inputMode={phone ? 'numeric' : undefined}
        pattern={phone ? '[0-9]{10}' : optional ? undefined : '.*\\S.*'}
        aria-describedby={phone ? `${name}-hint` : undefined} />
      {phone && <div className="form-text" id={`${name}-hint`}>Enter 10 digits.</div>}
    </div>
  )
}

function ContactForm({ profile, onSaved }: { profile: PatientProfile; onSaved: (profile: PatientProfile) => void }) {
  const { pending, error, write } = usePatientWrite()
  const { address, emergencyContact } = profile

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    void write(() => updateContact({
      phoneNumber: formText(form, 'phoneNumber'),
      address: {
        addressLine1: formText(form, 'addressLine1'),
        addressLine2: formText(form, 'addressLine2') || null,
        city: formText(form, 'city'),
        state: formText(form, 'state'),
        postalCode: formText(form, 'postalCode'),
        country: formText(form, 'country'),
      },
      emergencyContact: {
        contactName: formText(form, 'contactName'),
        relationship: formText(form, 'relationship'),
        phoneNumber: formText(form, 'emergencyPhone'),
      },
    }), onSaved)
  }

  return (
    <form onSubmit={submit} aria-busy={pending} autoComplete="off">
      {error && <p role="alert" className="alert alert-danger">{error}</p>}
      <fieldset disabled={pending} className="mb-4">
        <legend className="h5">Contact details</legend>
        <div className="row g-3">
          <ContactInput name="phoneNumber" label="Phone number" value={profile.phoneNumber} phone />
        </div>
      </fieldset>
      <fieldset disabled={pending} className="mb-4">
        <legend className="h5">Address</legend>
        {!address && <p className="text-body-secondary">No address on file.</p>}
        <div className="row g-3">
          <ContactInput name="addressLine1" label="Address line 1" value={address?.addressLine1} />
          <ContactInput name="addressLine2" label="Address line 2 (optional)" value={address?.addressLine2} optional />
          <ContactInput name="city" label="City" value={address?.city} />
          <ContactInput name="state" label="State or region" value={address?.state} />
          <ContactInput name="postalCode" label="Postal code" value={address?.postalCode} />
          <ContactInput name="country" label="Country" value={address?.country} />
        </div>
      </fieldset>
      <fieldset disabled={pending} className="mb-4">
        <legend className="h5">Emergency contact</legend>
        {!emergencyContact && <p className="text-body-secondary">No emergency contact on file.</p>}
        <div className="row g-3">
          <ContactInput name="contactName" label="Contact name" value={emergencyContact?.contactName} />
          <ContactInput name="relationship" label="Relationship" value={emergencyContact?.relationship} />
          <ContactInput name="emergencyPhone" label="Emergency contact phone" value={emergencyContact?.phoneNumber} phone />
        </div>
      </fieldset>
      <button className="btn btn-primary" type="submit" disabled={pending}>{pending ? 'Saving…' : 'Save contact details'}</button>
    </form>
  )
}

export function PatientProfilePage() {
  const resource = usePatientResource<PatientProfile>(patientPaths.profile)
  const [savedVersion, setSavedVersion] = useState(0)
  const profile = resource.data

  return (
    <section className="portal-surface">
      <PageHeading title="Profile" actions={profile && <FhirDownloadButton resource="profile" />} />
      <PatientResourceStatus {...resource} />
      {profile && (
        <>
          <dl className="row gy-2 mb-4 pb-3 border-bottom">
            <div className="col-md-4"><dt>Name</dt><dd className="text-break">{profile.fullName}</dd></div>
            <div className="col-md-4"><dt>Email</dt><dd className="text-break">{profile.email}</dd></div>
            <div className="col-md-4"><dt>Patient ID</dt><dd className="text-break">{profile.patientId}</dd></div>
          </dl>
          {savedVersion > 0 && <p className="alert alert-success" role="status">Contact details saved.</p>}
          <ContactForm profile={profile} key={savedVersion} onSaved={(saved) => {
            resource.showSaved(saved)
            setSavedVersion((version) => version + 1)
          }} />
        </>
      )}
    </section>
  )
}
