import { useEffect } from 'react'
import clsx from 'clsx'
import { pushEscLayer } from '../../app/shortcuts.js'
import { useTranslate } from '../../i18n/index.js'
import { IconCloseOutline16 } from '../base/icons.js'
import { IconButton } from '../base/IconButton.js'
import { usePresence } from '../base/usePresence.js'
import { closeSearchPanel, useSearchPanel } from './searchPanelState.js'
import { SourceCard } from './SourceCard.js'
import styles from './SearchPanel.module.css'

/** 右侧「搜索结果」面板 */
export const SearchPanel = () => {
  const t = useTranslate()
  const entry = useSearchPanel((state) => state.entry)
  const sources = useSearchPanel((state) => state.sources)
  const { mounted, exiting } = usePresence(entry !== null, 200)
  // Esc = 返回上一级：优先收起搜索结果面板
  useEffect(() => {
    if (entry === null) {
      return
    }
    return pushEscLayer(() => {
      closeSearchPanel()
      return true
    })
  }, [entry])
  if (!mounted) {
    return null
  }
  return (
    <aside className={clsx(styles.panel, exiting ? styles.panelExit : styles.panelEnter)}>
      <div className={styles.header}>
        <div role="heading" className={styles.title}>
          {t('searchResult')}
        </div>
        <IconButton
          icon={<IconCloseOutline16 />}
          aria-label={t('close')}
          onClick={closeSearchPanel}
        />
      </div>
      <div className={styles.content}>
        {sources.map((source) => (
          <SourceCard key={source.url} source={source} className={styles.item} />
        ))}
      </div>
    </aside>
  )
}
