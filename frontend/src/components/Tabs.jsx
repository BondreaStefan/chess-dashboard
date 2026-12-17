import { useId, useState } from 'react'
import './Tabs.css'

export default function Tabs({ tabs }) {
  const [activeId, setActiveId] = useState(tabs[0].id)
  const baseId = useId()

  const active = tabs.find((tab) => tab.id === activeId)

  return (
    <div className="tabs">
      <div role="tablist" className="tabs__list">
        {tabs.map((tab) => (
          <button
            key={tab.id}
            id={`${baseId}-tab-${tab.id}`}
            type="button"
            role="tab"
            aria-selected={tab.id === activeId}
            aria-controls={`${baseId}-panel`}
            className="tabs__tab"
            onClick={() => setActiveId(tab.id)}
          >
            {tab.label}
          </button>
        ))}
      </div>

      <div
        id={`${baseId}-panel`}
        role="tabpanel"
        aria-labelledby={`${baseId}-tab-${activeId}`}
      >
        {active.content}
      </div>
    </div>
  )
}