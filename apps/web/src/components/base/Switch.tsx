import clsx from 'clsx'
import { haptic } from '../../services/haptics.js'
import styles from './Switch.module.css'

export const Switch = ({
  on,
  onChange,
  ariaLabel,
}: {
  on: boolean
  onChange: (on: boolean) => void
  ariaLabel: string
}) => (
  <button
    type="button"
    role="switch"
    aria-checked={on}
    aria-label={ariaLabel}
    className={clsx(styles.switch, on && styles.on)}
    onClick={() => {
      haptic('tap')
      onChange(!on)
    }}
  >
    <span className={styles.knob} />
  </button>
)
