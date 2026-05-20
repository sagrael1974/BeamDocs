// BeamDocs design tokens + icon library
// Single source of truth for colors, type, spacing, icons.

const T = {
  // Surfaces — warm "paper" palette
  paper:        '#F6F2EA',   // primary background (warm off-white)
  paperDeep:    '#EFE9DC',   // recessed surfaces
  paperEdge:    '#E8E2D5',   // hairline borders
  surface:      '#FFFFFF',   // cards / sheets

  // Ink — text + dark surfaces
  ink:          '#0F1A23',   // primary text, dark surfaces
  inkSoft:      '#2A3540',   // secondary text
  muted:        '#6B7480',   // tertiary text
  mutedSoft:    '#9AA3AD',   // captions / metadata
  hairline:     '#ECE6D8',   // subtle dividers on paper
  hairlineCool: '#E5E8EC',   // dividers on white

  // Beam — signature amber accent (the "scanner light")
  beam:         '#C88A3D',   // primary accent
  beamDeep:     '#9E6A26',   // pressed / hover
  beamSoft:     '#F2E4CC',   // tinted backgrounds
  beamTint:     '#FAF1DF',   // subtlest wash
  beamInk:      '#5C3D14',   // text on beam fills

  // Semantic
  success:      '#3E7C5F',
  successSoft:  '#E1ECE5',
  danger:       '#B14B3C',
  dangerSoft:   '#F1DDD8',
  info:         '#3E6280',
  infoSoft:     '#DDE5ED',

  // Type
  display:      '"Instrument Sans", -apple-system, BlinkMacSystemFont, system-ui, sans-serif',
  mono:         '"JetBrains Mono", ui-monospace, Menlo, Consolas, monospace',
};

// Reusable inline-SVG icon set. Stroke 1.75, rounded joins.
function Icon({ name, size = 20, color = 'currentColor', stroke = 1.75, fill = false, style }) {
  const p = {
    width: size, height: size, viewBox: '0 0 24 24',
    fill: fill ? color : 'none',
    stroke: fill ? 'none' : color,
    strokeWidth: stroke, strokeLinecap: 'round', strokeLinejoin: 'round',
    style,
  };
  switch (name) {
    case 'search':    return <svg {...p}><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>;
    case 'camera':    return <svg {...p}><path d="M3 8h3l2-3h8l2 3h3v11H3z"/><circle cx="12" cy="13" r="4"/></svg>;
    case 'scan':      return <svg {...p}><path d="M4 8V5a1 1 0 0 1 1-1h3M16 4h3a1 1 0 0 1 1 1v3M20 16v3a1 1 0 0 1-1 1h-3M8 20H5a1 1 0 0 1-1-1v-3M3 12h18"/></svg>;
    case 'plus':      return <svg {...p}><path d="M12 5v14M5 12h14"/></svg>;
    case 'share':     return <svg {...p}><path d="M12 4v12M8 8l4-4 4 4M5 16v3a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-3"/></svg>;
    case 'download':  return <svg {...p}><path d="M12 4v12M8 12l4 4 4-4M5 20h14"/></svg>;
    case 'print':     return <svg {...p}><path d="M7 4h10v6H7zM5 10h14v7a1 1 0 0 1-1 1h-2v-4H8v4H6a1 1 0 0 1-1-1zM8 18v3h8v-3"/></svg>;
    case 'sign':      return <svg {...p}><path d="M4 19s2.5-6 6.5-6 4 4 8 4M3 19h18"/></svg>;
    case 'ocr':       return <svg {...p}><path d="M4 7V5a1 1 0 0 1 1-1h2M17 4h2a1 1 0 0 1 1 1v2M20 17v2a1 1 0 0 1-1 1h-2M7 20H5a1 1 0 0 1-1-1v-2M8 10h8M8 14h5"/></svg>;
    case 'trash':     return <svg {...p}><path d="M4 7h16M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2M6 7l1 13a1 1 0 0 0 1 1h8a1 1 0 0 0 1-1l1-13M10 11v6M14 11v6"/></svg>;
    case 'folder':    return <svg {...p}><path d="M3 7a1 1 0 0 1 1-1h5l2 2h8a1 1 0 0 1 1 1v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/></svg>;
    case 'folder-fill': return <svg {...p} fill={color} stroke="none"><path d="M3 7a1 1 0 0 1 1-1h5l2 2h8a1 1 0 0 1 1 1v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/></svg>;
    case 'file':      return <svg {...p}><path d="M7 3h7l5 5v12a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z"/><path d="M14 3v5h5"/></svg>;
    case 'more':      return <svg {...p} fill={color} stroke="none"><circle cx="5" cy="12" r="1.5"/><circle cx="12" cy="12" r="1.5"/><circle cx="19" cy="12" r="1.5"/></svg>;
    case 'more-v':    return <svg {...p} fill={color} stroke="none"><circle cx="12" cy="5" r="1.5"/><circle cx="12" cy="12" r="1.5"/><circle cx="12" cy="19" r="1.5"/></svg>;
    case 'back':      return <svg {...p}><path d="M15 5l-7 7 7 7"/></svg>;
    case 'close':     return <svg {...p}><path d="M6 6l12 12M18 6L6 18"/></svg>;
    case 'flash':     return <svg {...p}><path d="M13 3 5 14h5l-1 7 9-12h-6z"/></svg>;
    case 'flash-off': return <svg {...p}><path d="M13 3 5 14h5l-1 7 9-12h-6zM4 4l16 16"/></svg>;
    case 'grid':      return <svg {...p}><path d="M4 4h16v16H4zM12 4v16M4 12h16"/></svg>;
    case 'filter':    return <svg {...p}><path d="M4 5h16l-6 8v6l-4-2v-4z"/></svg>;
    case 'check':     return <svg {...p}><path d="M5 13l4 4 10-10"/></svg>;
    case 'edit':      return <svg {...p}><path d="M16 4l4 4-11 11H5v-4z"/></svg>;
    case 'star':      return <svg {...p}><path d="m12 4 2.5 5 5.5.8-4 3.9.9 5.5L12 16.6 7.1 19.2 8 13.7l-4-3.9 5.5-.8z"/></svg>;
    case 'tag':       return <svg {...p}><path d="M3 12V5a2 2 0 0 1 2-2h7l9 9-9 9z"/><circle cx="8" cy="8" r="1.2" fill={color}/></svg>;
    case 'sort':      return <svg {...p}><path d="M4 6h16M6 12h12M9 18h6"/></svg>;
    case 'sparkles':  return <svg {...p}><path d="M12 3l1.6 4.4L18 9l-4.4 1.6L12 15l-1.6-4.4L6 9l4.4-1.6zM19 14l.8 2.2L22 17l-2.2.8L19 20l-.8-2.2L16 17l2.2-.8zM5 16l.7 2 2 .7-2 .7L5 21l-.7-2-2-.7 2-.7z"/></svg>;
    case 'shield':    return <svg {...p}><path d="M12 3l8 3v6c0 5-4 8-8 9-4-1-8-4-8-9V6z"/></svg>;
    case 'home':      return <svg {...p}><path d="M4 11l8-7 8 7v9a1 1 0 0 1-1 1h-4v-7h-6v7H5a1 1 0 0 1-1-1z"/></svg>;
    case 'home-fill': return <svg {...p} fill={color} stroke="none"><path d="M4 11l8-7 8 7v9a1 1 0 0 1-1 1h-4v-7h-6v7H5a1 1 0 0 1-1-1z"/></svg>;
    case 'tools':     return <svg {...p}><path d="M15 6a3 3 0 1 1 3 3l-9 9H6v-3z"/></svg>;
    case 'eye':       return <svg {...p}><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/></svg>;
    case 'chev-r':    return <svg {...p}><path d="M9 5l7 7-7 7"/></svg>;
    case 'chev-d':    return <svg {...p}><path d="M5 9l7 7 7-7"/></svg>;
    case 'cloud':     return <svg {...p}><path d="M7 18a4 4 0 0 1 0-8 5 5 0 0 1 10 1 3 3 0 0 1 0 6H7z"/></svg>;
    case 'lock':      return <svg {...p}><rect x="5" y="11" width="14" height="9" rx="1"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg>;
    case 'diamond':   return <svg {...p}><path d="M6 4h12l4 6-10 11L2 10z"/></svg>;
    case 'history':   return <svg {...p}><path d="M3 12a9 9 0 1 0 3-6.7L3 8M3 4v4h4M12 8v4l3 2"/></svg>;
    case 'card':      return <svg {...p}><rect x="3" y="6" width="18" height="12" rx="2"/><path d="M3 10h18M7 15h3"/></svg>;
    case 'receipt':   return <svg {...p}><path d="M5 3v18l2-1 2 1 2-1 2 1 2-1 2 1 2-1V3z"/><path d="M9 8h6M9 12h6M9 16h4"/></svg>;
    case 'import':    return <svg {...p}><path d="M12 16V4M16 12l-4 4-4-4M4 20h16"/></svg>;
    case 'multipage': return <svg {...p}><path d="M9 5h7l3 3v10a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z"/><path d="M6 8v11a1 1 0 0 0 1 1h9M16 5v3h3"/></svg>;
    case 'idcard':    return <svg {...p}><rect x="3" y="6" width="18" height="13" rx="2"/><circle cx="9" cy="12" r="2"/><path d="M14 11h4M14 14h3M6 17h12"/></svg>;
    case 'settings':  return <svg {...p}><circle cx="12" cy="12" r="3"/><path d="M19 12c0-.5-.1-1-.2-1.4l2-1.4-1.8-3.1-2.3.8c-.7-.6-1.5-1-2.3-1.3L14 3h-4l-.4 2.6c-.8.3-1.6.7-2.3 1.3l-2.3-.8L3.2 9.2l2 1.4c-.1.5-.2 1-.2 1.4s.1 1 .2 1.4l-2 1.4 1.8 3.1 2.3-.8c.7.6 1.5 1 2.3 1.3L10 21h4l.4-2.6c.8-.3 1.6-.7 2.3-1.3l2.3.8 1.8-3.1-2-1.4c.1-.5.2-1 .2-1.4z"/></svg>;
    case 'crop':      return <svg {...p}><path d="M6 2v16a1 1 0 0 0 1 1h15M2 6h16a1 1 0 0 1 1 1v15"/></svg>;
    case 'rotate':    return <svg {...p}><path d="M4 12a8 8 0 0 1 14-5l2 2M20 4v4h-4"/></svg>;
    default: return null;
  }
}

Object.assign(window, { T, Icon });
