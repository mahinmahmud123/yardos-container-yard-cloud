import { t } from './i18n'

const TYPE_KEYS = {
  DRY: 'specDry',
  REEFER: 'specReefer',
  OPEN_TOP: 'specOpenTop',
  FLAT_RACK: 'specFlatRack',
  TANK: 'specTank'
}

const ROLE_KEYS = {
  ADMIN: 'roleAdmin',
  SUPERVISOR: 'roleSupervisor',
  OPERATOR: 'roleOperator',
  OPERATIONS: 'roleOperations'
}

export function specTypeLabel(code) {
  if (!code) return '—'
  return TYPE_KEYS[code] ? t(TYPE_KEYS[code]) : code
}

export function roleLabel(code) {
  if (!code) return '—'
  return ROLE_KEYS[code] ? t(ROLE_KEYS[code]) : code
}
