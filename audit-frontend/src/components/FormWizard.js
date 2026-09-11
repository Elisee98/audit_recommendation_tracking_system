import React from 'react';
import './FormWizard.css';

/**
 * Reusable multi-step wizard shell.
 *
 * Renders a horizontal progress stepper (numbered circles with a checkmark for
 * completed steps), a "Step N of M — <label>" title, an animated content panel,
 * and lets the parent own the actual footer buttons (Back / Next / Submit) so
 * each form keeps its own validation and submission behaviour.
 *
 * Props:
 *  - steps:      [{ id, label }]
 *  - activeStep: current step index (0-based)
 *  - maxReached: highest step the user has reached; steps up to this value are
 *                clickable so users can jump back to an earlier step.
 *  - onStepClick: (index) => void — called when the user clicks a reachable step.
 *                 The parent decides whether to jump (validation + navigation).
 */
const FormWizard = ({ steps = [], activeStep = 0, maxReached = 0, onStepClick, children }) => {
  const stepCount = steps.length;
  const current = Math.min(Math.max(activeStep, 0), Math.max(stepCount - 1, 0));

  const handleStepClick = (index) => {
    if (!onStepClick || index > maxReached) return;
    onStepClick(index);
  };

  return (
    <div className="form-wizard">
      <div className="form-wizard-header">
        <nav className="form-wizard-steps" aria-label="Form progress">
          {steps.map((item, i) => {
            const state = i < current ? 'completed' : i === current ? 'active' : 'upcoming';
            const clickable = i <= maxReached;
            return (
              <React.Fragment key={item.id}>
                <button
                  type="button"
                  className={`form-wizard-step ${state}${clickable ? ' clickable' : ''}`}
                  onClick={() => handleStepClick(i)}
                  disabled={!clickable}
                  aria-current={i === current ? 'step' : undefined}
                  aria-label={`${item.label}${i < current ? ' (completed)' : ''}`}
                >
                  <span className="form-wizard-dot">
                    {state === 'completed' ? (
                      <svg
                        width="12"
                        height="12"
                        viewBox="0 0 24 24"
                        fill="none"
                        stroke="currentColor"
                        strokeWidth="3"
                        strokeLinecap="round"
                        strokeLinejoin="round"
                        aria-hidden="true"
                      >
                        <polyline points="20 6 9 17 4 12" />
                      </svg>
                    ) : (
                      i + 1
                    )}
                  </span>
                  <span className="form-wizard-label">{item.label}</span>
                </button>
                {i < stepCount - 1 && <span className="form-wizard-connector" aria-hidden="true" />}
              </React.Fragment>
            );
          })}
        </nav>
        <p className="form-wizard-title">
          Step {current + 1} of {stepCount} — {steps[current]?.label}
        </p>
      </div>

      {/* key forces a remount on step change so the entrance animation replays */}
      <div key={current} className="form-wizard-panel">
        {children}
      </div>
    </div>
  );
};

export default FormWizard;