// Shared UI primitives used across BeamDocs screens.

// ── Bottom navigation (Material 3 inspired) ──────────────────
function BottomNav({ active = 'home' }) {
  const items = [
    { id: 'home',     label: 'Home',     icon: 'home' },
    { id: 'files',    label: 'Files',    icon: 'folder' },
    { id: 'tools',    label: 'Tools',    icon: 'tools' },
    { id: 'settings', label: 'Settings', icon: 'settings' },
  ];
  return (
    <div style={{
      display: 'flex', justifyContent: 'space-around', alignItems: 'center',
      height: 72, padding: '8px 8px 12px', background: T.surface,
      borderTop: `1px solid ${T.hairlineCool}`,
    }}>
      {items.map(it => {
        const on = it.id === active;
        return (
          <div key={it.id} style={{
            display: 'flex', flexDirection: 'column', alignItems: 'center',
            gap: 4, flex: 1, cursor: 'pointer',
          }}>
            <div style={{
              width: 56, height: 28, borderRadius: 999,
              display: 'flex', alignItems: 'center', justifyContent: 'center',
              background: on ? T.beamSoft : 'transparent',
              transition: 'background .15s',
            }}>
              <Icon name={on ? (it.icon === 'home' ? 'home-fill' : it.icon) : it.icon}
                size={20} color={on ? T.beamInk : T.inkSoft}
                stroke={on ? 2 : 1.75} />
            </div>
            <div style={{
              fontFamily: T.display, fontSize: 11,
              fontWeight: on ? 600 : 500,
              color: on ? T.ink : T.muted,
              letterSpacing: 0.1,
            }}>{it.label}</div>
          </div>
        );
      })}
    </div>
  );
}

// ── App bar with title + optional left/right slots ──────────
function AppBar({ left, title, right, sub, dense = false }) {
  return (
    <div style={{
      padding: dense ? '8px 16px 8px' : '8px 16px 4px',
      background: T.paper,
    }}>
      <div style={{
        height: 48, display: 'flex', alignItems: 'center', gap: 8,
      }}>
        <div style={{ width: 40, display: 'flex', alignItems: 'center' }}>{left}</div>
        <div style={{ flex: 1, textAlign: 'center', fontFamily: T.display, fontSize: 15, fontWeight: 600, color: T.ink, letterSpacing: -0.1 }}>
          {title}
          {sub && <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3, marginTop: 1 }}>{sub}</div>}
        </div>
        <div style={{ width: 40, display: 'flex', justifyContent: 'flex-end', gap: 4 }}>{right}</div>
      </div>
    </div>
  );
}

// ── Round 40px icon button ───────────────────────────────────
function IconBtn({ name, onClick, color, bg = 'transparent', size = 40, iconSize = 20 }) {
  return (
    <div onClick={onClick} style={{
      width: size, height: size, borderRadius: '50%',
      display: 'flex', alignItems: 'center', justifyContent: 'center',
      background: bg, cursor: 'pointer',
    }}>
      <Icon name={name} size={iconSize} color={color || T.ink} />
    </div>
  );
}

// ── Document thumbnail (fake paper preview) ─────────────────
function DocThumb({ w = 56, h = 72, type = 'doc', pages = 1, color = T.beam }) {
  // Subtle paper card with content lines suggesting doc type
  const lines = {
    invoice:  [0.6, 1, 0.9, 0.5, 0, 0.7, 0.8, 0],
    receipt:  [0.5, 0.9, 0.7, 0.6, 0.4, 0.8],
    id:       [0.4, 0.7, 0.5],
    contract: [0.9, 0.95, 0.85, 0.9, 0.7, 0.95, 0.9, 0.85, 0.7],
    letter:   [0.9, 0.95, 0.85, 0.9, 0.95],
    doc:      [0.8, 0.9, 0.7, 0.85, 0.6],
  }[type] || [0.8, 0.9, 0.7];
  return (
    <div style={{
      width: w, height: h, position: 'relative', flexShrink: 0,
    }}>
      {pages > 1 && (
        <>
          <div style={{
            position: 'absolute', inset: 0, transform: 'translate(4px, 4px) rotate(2deg)',
            background: T.surface, borderRadius: 4,
            boxShadow: `0 1px 0 ${T.paperEdge}, 0 2px 6px rgba(15,26,35,.05)`,
          }} />
          <div style={{
            position: 'absolute', inset: 0, transform: 'translate(2px, 2px) rotate(-1deg)',
            background: T.surface, borderRadius: 4,
            boxShadow: `0 1px 0 ${T.paperEdge}, 0 2px 6px rgba(15,26,35,.05)`,
          }} />
        </>
      )}
      <div style={{
        position: 'absolute', inset: 0, background: T.surface, borderRadius: 4,
        boxShadow: `0 1px 0 ${T.paperEdge}, 0 4px 12px rgba(15,26,35,.08)`,
        padding: '8px 6px', display: 'flex', flexDirection: 'column', gap: 3,
        overflow: 'hidden',
      }}>
        {/* type accent strip */}
        <div style={{ height: 3, width: w * 0.3, background: color, borderRadius: 999, marginBottom: 2 }} />
        {lines.map((l, i) => (
          <div key={i} style={{
            height: 2, width: `${l * 100}%`,
            background: l === 0 ? 'transparent' : T.paperEdge,
            borderRadius: 1,
          }} />
        ))}
      </div>
    </div>
  );
}

// ── Chip / pill ──────────────────────────────────────────────
function Chip({ children, active = false, icon, onClick, tone = 'neutral' }) {
  const palette = {
    neutral: { bg: T.paperDeep,   fg: T.inkSoft, border: T.paperEdge },
    active:  { bg: T.ink,         fg: T.paper,   border: T.ink },
    beam:    { bg: T.beamSoft,    fg: T.beamInk, border: T.beamSoft },
    outline: { bg: 'transparent', fg: T.inkSoft, border: T.paperEdge },
  }[active ? 'active' : tone];
  return (
    <div onClick={onClick} style={{
      display: 'inline-flex', alignItems: 'center', gap: 6,
      height: 32, padding: '0 12px', borderRadius: 999,
      background: palette.bg, color: palette.fg,
      border: `1px solid ${palette.border}`,
      fontFamily: T.display, fontSize: 13, fontWeight: 500,
      cursor: 'pointer', whiteSpace: 'nowrap',
    }}>
      {icon && <Icon name={icon} size={14} color={palette.fg} />}
      {children}
    </div>
  );
}

// ── Section header ──────────────────────────────────────────
function SectionHeader({ title, action, count }) {
  return (
    <div style={{
      display: 'flex', alignItems: 'baseline', justifyContent: 'space-between',
      padding: '8px 0',
    }}>
      <div style={{ display: 'flex', alignItems: 'baseline', gap: 8 }}>
        <div style={{ fontFamily: T.display, fontSize: 15, fontWeight: 600, color: T.ink, letterSpacing: -0.1 }}>{title}</div>
        {count !== undefined && (
          <div style={{ fontFamily: T.mono, fontSize: 11, color: T.muted, letterSpacing: 0.3 }}>{count}</div>
        )}
      </div>
      {action && (
        <div style={{ fontFamily: T.display, fontSize: 13, fontWeight: 500, color: T.beam, cursor: 'pointer' }}>{action}</div>
      )}
    </div>
  );
}

// ── Type badge (small pill, like "Invoice", "Receipt") ──────
function TypeBadge({ type }) {
  const map = {
    Invoice:  { fg: '#5C3D14', bg: T.beamSoft },
    Receipt:  { fg: '#3E6280', bg: T.infoSoft },
    ID:       { fg: '#3E7C5F', bg: T.successSoft },
    Contract: { fg: '#5C3D14', bg: T.beamSoft },
    Letter:   { fg: T.inkSoft, bg: T.paperDeep },
  };
  const c = map[type] || { fg: T.inkSoft, bg: T.paperDeep };
  return (
    <div style={{
      display: 'inline-flex', alignItems: 'center', height: 20, padding: '0 8px',
      borderRadius: 4, background: c.bg, color: c.fg,
      fontFamily: T.mono, fontSize: 10, fontWeight: 500,
      letterSpacing: 0.4, textTransform: 'uppercase',
    }}>{type}</div>
  );
}

Object.assign(window, { BottomNav, AppBar, IconBtn, DocThumb, Chip, SectionHeader, TypeBadge });
