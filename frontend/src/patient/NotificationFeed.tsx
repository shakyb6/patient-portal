import { Link } from 'react-router-dom'
import { clinicDateTime } from '../appointments/appointmentDisplay'
import { appointmentPath } from '../appointments/appointmentRequests'
import { EmptyState } from '../components/PortalUi'
import { formatInstant, patientPaths, recordPath } from './patientResources'
import type { PatientNotification } from './patientResources'
import './patientNotifications.css'

const presentation = {
  APPOINTMENT_REMINDER: { symbol: '◷', tone: 'info', timeLabel: 'Appointment time' },
  APPOINTMENT_CONFIRMED: { symbol: '✓', tone: 'success', timeLabel: 'Appointment time' },
  APPOINTMENT_CANCELLED: { symbol: '×', tone: 'neutral', timeLabel: 'Cancelled slot' },
  APPOINTMENT_RESCHEDULED: { symbol: '↻', tone: 'info', timeLabel: 'New appointment time' },
  INSURANCE_VERIFIED: { symbol: '✓', tone: 'success', timeLabel: '' },
  INSURANCE_REJECTED: { symbol: '!', tone: 'attention', timeLabel: '' },
} satisfies Record<PatientNotification['type'], { symbol: string; tone: string; timeLabel: string }>

function NotificationLinks({ notification }: { notification: PatientNotification }) {
  const { type, sourceId, replacementAppointmentId } = notification
  if (type === 'INSURANCE_VERIFIED' || type === 'INSURANCE_REJECTED') {
    return <Link to={recordPath(patientPaths.insurance, sourceId)}>View insurance submission</Link>
  }

  if (type === 'APPOINTMENT_RESCHEDULED' && replacementAppointmentId) {
    return (
      <div className="notification-links">
        <Link to={appointmentPath(replacementAppointmentId)}>View replacement appointment</Link>
        <Link to={appointmentPath(sourceId)}>View original appointment</Link>
      </div>
    )
  }

  return <Link to={appointmentPath(sourceId)}>View appointment</Link>
}

export function NotificationFeed({ items, compact = false, emptyTitle = 'You have no notifications.' }: {
  items: PatientNotification[]
  compact?: boolean
  emptyTitle?: string
}) {
  if (!items.length) return <EmptyState title={emptyTitle} />
  const Title = compact ? 'h3' : 'h2'

  return (
    <ul role="list" className={`notification-feed list-unstyled mb-0${compact ? ' notification-feed-compact' : ''}`}>
      {items.map((notification) => {
        const appearance = presentation[notification.type] ?? presentation.APPOINTMENT_REMINDER
        const { title, createdAt, bookedStart, notificationId } = notification
        return (
          <li className={`notification-item notification-${appearance.tone}`} key={notificationId}>
            <span className="notification-mark" aria-hidden="true">{appearance.symbol}</span>
            <div className="notification-content">
              <div className="notification-heading">
                <Title className="h6 mb-0">{title}</Title>
                <time className="small text-body-secondary" dateTime={createdAt}>{formatInstant(createdAt)}</time>
              </div>
              {!compact && bookedStart && (
                <p className="notification-slot small mb-0">
                  <span className="fw-semibold">{appearance.timeLabel || 'Appointment time'}</span>
                  {' · '}<time dateTime={bookedStart}>{clinicDateTime(bookedStart)}</time> (clinic time)
                </p>
              )}
              {notification.sourceId && (
                <div className="notification-actions small">
                  <NotificationLinks notification={notification} />
                </div>
              )}
            </div>
          </li>
        )
      })}
    </ul>
  )
}
