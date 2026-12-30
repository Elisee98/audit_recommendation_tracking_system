import React, { useEffect, useMemo, useState } from 'react';
import Navbar from './Navbar';
import { auditRecommendationService } from '../services/api';
import './WorkflowActivityPage.css';

const dateTime = (value) => value ? new Date(value).toLocaleString() : 'Date unavailable';
const readable = (value) => (value || 'Workflow update').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase());

export default function WorkflowActivityPage() {
  const [recommendations, setRecommendations] = useState([]);
  const [selectedId, setSelectedId] = useState('');
  const [activities, setActivities] = useState([]);
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [activityLoading, setActivityLoading] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    auditRecommendationService.getAllRecommendations().then((rows) => {
      if (active) setRecommendations([...(rows || [])].sort((a, b) => (b.updatedAt || '').localeCompare(a.updatedAt || '')));
    }).catch((e) => active && setError(e.message || 'Could not load workflow activity')).finally(() => active && setLoading(false));
    return () => { active = false; };
  }, []);
  useEffect(() => {
    if (!selectedId) { setActivities([]); return undefined; }
    let active = true;
    setActivityLoading(true); setError('');
    auditRecommendationService.getChangeLogs(selectedId).then((rows) => active && setActivities(rows || []))
      .catch((e) => active && setError(e.message || 'Could not load activity history'))
      .finally(() => active && setActivityLoading(false));
    return () => { active = false; };
  }, [selectedId]);
  const selected = useMemo(() => recommendations.find((r) => String(r.id) === String(selectedId)), [recommendations, selectedId]);
  const filtered = useMemo(() => recommendations.filter((r) => `${r.recommendationNumber} ${r.findingTitle} ${r.workflowStatus} ${r.recommendationType}`.toLowerCase().includes(query.toLowerCase())), [recommendations, query]);
  return <Navbar activePage="workflow-activity"><main className="workflow-activity">
    <header className="workflow-activity-header"><div><p className="workflow-eyebrow">AUDIT TRACKING</p><h1>Workflow activity</h1><p>Follow decisions and updates for each recommendation.</p></div><div className="workflow-count"><strong>{recommendations.length}</strong><span>recommendations</span></div></header>
    {error && <div className="workflow-error" role="alert">{error}</div>}
    <div className="workflow-layout">
      <section className="workflow-list-panel"><div className="workflow-panel-heading"><h2>Recommendations</h2><span>{filtered.length}</span></div><label className="workflow-search"><span className="sr-only">Search recommendations</span><input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search number, title, status?" /></label>
        <div className="workflow-recommendations">{loading ? <p className="workflow-empty">Loading recommendations?</p> : filtered.length ? filtered.map((rec) => <button key={rec.id} type="button" aria-pressed={selectedId === String(rec.id)} className={`workflow-rec${selectedId === String(rec.id) ? ' selected' : ''}`} onClick={() => setSelectedId(String(rec.id))}><span className="workflow-rec-top"><strong>{rec.recommendationNumber || `Recommendation ${rec.id}`}</strong><span className="workflow-type">{rec.recommendationType || 'Audit'}</span></span><span className="workflow-rec-title">{rec.findingTitle || 'Untitled finding'}</span><span className="workflow-rec-bottom"><span>{readable(rec.workflowStatus)}</span><span>{dateTime(rec.updatedAt)}</span></span></button>) : <p className="workflow-empty">No matching recommendations.</p>}</div>
      </section>
      <section className="workflow-timeline-panel"><div className="workflow-panel-heading"><div><h2>{selected?.recommendationNumber || 'Activity history'}</h2><p>{selected?.findingTitle || 'Select a recommendation to see its timeline.'}</p></div>{selected && <span className="workflow-status">{readable(selected.workflowStatus)}</span>}</div>
        {!selected ? <div className="workflow-empty workflow-empty-large">Choose a recommendation from the list to review its activity.</div> : activityLoading ? <p className="workflow-empty">Loading activity?</p> : activities.length ? <ol className="workflow-timeline">{activities.map((item) => <li key={item.id} className="workflow-event"><span className="workflow-event-dot"/><article><div className="workflow-event-heading"><h3>{readable(item.changeType)}</h3><time>{dateTime(item.changedAt)}</time></div>{item.fieldName && <p className="workflow-field">{readable(item.fieldName)}</p>}<p className="workflow-event-detail">{item.justification || [item.oldValue, item.newValue].filter(Boolean).join(' ? ') || 'Workflow activity recorded'}</p><p className="workflow-actor">{item.changedByName || item.changedByEmail || 'System'}</p></article></li>)}</ol> : <p className="workflow-empty">No activity has been recorded for this recommendation.</p>}
      </section>
    </div>
  </main></Navbar>;
}
