import { memo } from 'react'
import { useTranslate } from '../../i18n/index.js'
import { GENRE_ORDER, GENRES, type GenreId } from '../../services/chat/genres.js'
import { usePresets } from '../../services/chat/presets.js'
import { setSessionCreateOptions, useChatStore } from '../../services/chat/store.js'
import {
  CREATE_TEMPERATURE_MAX,
  CREATE_TEMPERATURE_MIN,
  DEFAULT_CREATE_TEMPERATURE,
  setWelcomeGenreId,
  setWelcomePresetId,
  setWelcomeTemperature,
  useWelcomeMode,
} from '../../modes/welcomeMode.js'
import { Select } from '../base/Select.js'
import styles from './CreateToolbar.module.css'

const NO_PRESET = 'none'

/**
 * 创作模式工具条（#4，decisions §2/§5：输入区上方轻量工具条）：
 * 预设（大肥鱼/自建/不预设）、体裁、采样温度滑杆，仅创作模式出现。
 * 欢迎页写 welcomeMode（建会话时绑定），会话内写会话（预设写快照，体裁/温度影响后续请求）。
 */
export const CreateToolbar = memo(function CreateToolbar({
  sessionId,
}: {
  sessionId: string | null
}) {
  const t = useTranslate()
  const custom = usePresets((state) => state.custom)
  const welcomePresetId = useWelcomeMode((state) => state.presetId)
  const welcomeGenreId = useWelcomeMode((state) => state.genreId)
  const welcomeTemperature = useWelcomeMode((state) => state.temperature)
  const session = useChatStore((state) =>
    sessionId !== null && Object.hasOwn(state.sessionCache, sessionId)
      ? state.sessionCache[sessionId]
      : undefined
  )
  const streaming = useChatStore(
    (state) => sessionId !== null && Object.hasOwn(state.streaming, sessionId)
  )

  const inSession = sessionId !== null
  const disabled = inSession && streaming
  const presetId = inSession ? (session?.preset?.id ?? NO_PRESET) : welcomePresetId
  const genreId = inSession ? (session?.genreId ?? 'free') : welcomeGenreId
  const temperature = inSession
    ? (session?.temperature ?? DEFAULT_CREATE_TEMPERATURE)
    : welcomeTemperature

  // 预设选项：不预设 + 本地预设（含内置种子）；导入会话的快照预设不在列表时按其名字补一项
  const presets = custom
  const options = [
    { value: NO_PRESET, label: t('createPresetNone') },
    ...presets.map((preset) => ({ value: preset.id, label: preset.name })),
    ...(inSession &&
    session?.preset &&
    !presets.some((preset) => preset.id === session.preset?.id) &&
    session.preset.id !== NO_PRESET
      ? [{ value: session.preset.id, label: session.preset.name }]
      : []),
  ]

  const applyPreset = (value: string) => {
    if (inSession) {
      setSessionCreateOptions(sessionId, { presetId: value })
    } else {
      setWelcomePresetId(value)
    }
  }
  const applyGenre = (value: GenreId) => {
    if (inSession) {
      setSessionCreateOptions(sessionId, { genreId: value })
    } else {
      setWelcomeGenreId(value)
    }
  }
  const applyTemperature = (value: number) => {
    if (inSession) {
      setSessionCreateOptions(sessionId, { temperature: value })
    } else {
      setWelcomeTemperature(value)
    }
  }

  return (
    <div className={styles.toolbar}>
      <div className={styles.group}>
        <span className={styles.label}>{t('createPresetLabel')}</span>
        <Select
          ariaLabel={t('createPresetLabel')}
          className={styles.select}
          value={presetId}
          options={options}
          onChange={applyPreset}
          disabled={disabled}
        />
      </div>
      <div className={styles.group}>
        <span className={styles.label}>{t('createGenreLabel')}</span>
        <Select
          ariaLabel={t('createGenreLabel')}
          className={styles.select}
          value={genreId}
          options={GENRE_ORDER.map((id) => ({ value: id, label: t(GENRES[id].labelKey) }))}
          onChange={(value) => applyGenre(value as GenreId)}
          disabled={disabled}
        />
      </div>
      <div className={styles.group}>
        <span className={styles.label}>{t('createTemperatureLabel')}</span>
        <input
          type="range"
          min={CREATE_TEMPERATURE_MIN}
          max={CREATE_TEMPERATURE_MAX}
          step={0.01}
          value={temperature}
          disabled={disabled}
          aria-label={t('createTemperatureLabel')}
          className={styles.range}
          onChange={(event) => applyTemperature(Number(event.target.value))}
        />
        <span className={styles.value}>{temperature.toFixed(2)}</span>
      </div>
    </div>
  )
})
