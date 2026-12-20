import {
  Droplets,
  Lightbulb,
  DoorOpen,
  AirVent,
  Projector,
  Building2,
  Wrench,
  FilePlus2,
  Send,
  MessageSquareText,
  Hammer,
  BadgeCheck,
  RotateCcw,
  Merge,
  Layers,
  RadioTower,
} from 'lucide-vue-next'

const CATEGORY_ICONS = {
  WATER: Droplets,
  ELECTRIC: Lightbulb,
  DOOR: DoorOpen,
  HVAC: AirVent,
  NETWORK: Projector,
  FACILITY: Building2,
  OTHER: Wrench,
}

const EVENT_ICONS = {
  CREATED: FilePlus2,
  ASSIGNED: Send,
  PROGRESS: Hammer,
  COMMENT: MessageSquareText,
  RESOLVED: BadgeCheck,
  ACCEPTED: BadgeCheck,
  REOPENED: RotateCcw,
  MERGED: Merge,
  ECHO_MERGED: Layers,
  RESONATED: RadioTower,
}

export function categoryIcon(code) {
  return CATEGORY_ICONS[code] || Wrench
}

export function eventIcon(type) {
  return EVENT_ICONS[type] || MessageSquareText
}
