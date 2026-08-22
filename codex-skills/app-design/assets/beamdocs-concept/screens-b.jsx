// BeamDocs — Screens 4-6: Files, Smart Sort, Paywall

// ═══════════════════════════════════════════════════════════
// SCREEN 4 — FILES / FOLDER MANAGEMENT (with multi-select)
// ═══════════════════════════════════════════════════════════
function FilesScreen() {
  const folders = [
    { name: 'Receipts',     count: 24, color: T.beam },
    { name: 'Invoices',     count: 12, color: T.info, selected: true },
    { name: 'ID & Personal', count: 6, color: T.success },
    { name: 'Contracts',    count: 8,  color: T.inkSoft },
  ];
  const files = [
    { name: 'Invoice_Amazon_Mar.pdf',  meta: '421 KB · Mar 12',  type: 'Invoice', thumb: 'invoice', pages: 3, selected: true },
    { name: 'Invoice_Vodafone_Mar.pdf', meta: '180 KB · Mar 08', type: 'Invoice', thumb: 'invoice', pages: 2 },
    { name: 'Invoice_Strom_Mar.pdf',   meta: '95 KB · Mar 02',   type: 'Invoice', thumb: 'invoice', pages: 1, selected: true },
    { name: 'Lease_Apartment.pdf',     meta: '2.4 MB · Feb 28',  type: 'Contract', thumb: 'contract', pages: 11 },
  ];
  return (
    <div style={{ background: T.paper, minHeight: '100%', display: 'flex', flexDirection: 'column' }}>
      {/* Selection header replaces app bar */}
      <div style={{
        background: T.ink, padding: '12px 12px 12px',
        display: 'flex', alignItems: 'center', gap: 4,
      }}>
        <IconBtn name="close" color={T.paper} />
        <div style={{ flex: 1, padding: '0 4px' }}>
          <div style={{ fontFamily: T.display, fontSize: 16, fontWeight: 600, color: T.paper, letterSpacing: -0.2 }}>
            3 selected
          </div>
          <div style={{ fontFamily: T.mono, fontSize: 10, color: 'rgba(246,242,234,.55)', letterSpacing: 0.3, marginTop: 1 }}>
            1 folder · 2 files
          </div>
        </div>
        <IconBtn name="share" color={T.paper} iconSize={18} />
        <IconBtn name="tag" color={T.paper} iconSize={18} />
        <IconBtn name="more-v" color={T.paper} iconSize={18} />
      </div>

      {/* Search */}
      <div style={{ padding: '12px 16px 4px' }}>
        <div style={{
          display: 'flex', alignItems: 'center', gap: 10,
          height: 44, background: T.surface, borderRadius: 12,
          padding: '0 14px', border: `1px solid ${T.hairlineCool}`,
        }}>
          <Icon name="search" size={18} color={T.muted} />
          <div style={{ flex: 1, fontFamily: T.display, fontSize: 14, color: T.mutedSoft }}>
            Search files, tags, contents…
          </div>
          <Icon name="filter" size={18} color={T.muted} />
        </div>
      </div>

      {/* Tabs */}
      <div style={{
        display: 'flex', padding: '12px 16px 0', gap: 24,
        borderBottom: `1px solid ${T.hairline}`,
      }}>
        {['All', 'Folders', 'Tags', 'Recent'].map((t, i) => (
          <div key={t} style={{
            padding: '8px 0 12px', cursor: 'pointer', position: 'relative',
          }}>
            <div style={{
              fontFamily: T.display, fontSize: 13,
              fontWeight: i === 0 ? 600 : 500,
              color: i === 0 ? T.ink : T.muted,
              letterSpacing: -0.1,
            }}>{t}</div>
            {i === 0 && (
              <div style={{
                position: 'absolute', bottom: -1, left: 0, right: 0,
                height: 2, background: T.beam, borderRadius: 1,
              }}/>
            )}
          </div>
        ))}
      </div>

      {/* Filter chips */}
      <div style={{
        display: 'flex', gap: 6, padding: '14px 16px 6px',
        overflowX: 'auto',
      }}>
        <Chip icon="sort" tone="outline">Sort: Date</Chip>
        <Chip tone="outline">All types</Chip>
        <Chip icon="star" tone="outline">Starred</Chip>
        <Chip tone="outline">Unsorted</Chip>
      </div>

      {/* Folders subhead */}
      <div style={{ padding: '8px 20px 4px' }}>
        <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.6, textTransform: 'uppercase', fontWeight: 500 }}>Folders · 6</div>
      </div>

      {/* Folder list rows (compact) */}
      <div style={{ padding: '0 16px' }}>
        {folders.map((f, i) => (
          <div key={i} style={{
            display: 'flex', alignItems: 'center', gap: 12,
            padding: '10px 12px',
            background: f.selected ? T.ink : T.surface,
            color: f.selected ? T.paper : T.ink,
            border: `1px solid ${f.selected ? T.ink : T.hairlineCool}`,
            borderRadius: 12, marginBottom: 6,
          }}>
            <div style={{
              width: 18, height: 18, borderRadius: 5,
              border: `1.5px solid ${f.selected ? T.beam : T.paperEdge}`,
              background: f.selected ? T.beam : 'transparent',
              display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0,
            }}>
              {f.selected && <Icon name="check" size={12} color={T.ink} stroke={2.5} />}
            </div>
            <div style={{
              width: 28, height: 28, borderRadius: 7,
              background: f.selected ? 'rgba(200,138,61,.18)' : `${f.color}1A`,
              display: 'flex', alignItems: 'center', justifyContent: 'center',
            }}>
              <Icon name="folder-fill" size={16} color={f.selected ? T.beam : f.color} />
            </div>
            <div style={{ flex: 1 }}>
              <div style={{ fontFamily: T.display, fontSize: 14, fontWeight: 600, letterSpacing: -0.1 }}>{f.name}</div>
            </div>
            <div style={{ fontFamily: T.mono, fontSize: 10, color: f.selected ? 'rgba(246,242,234,.55)' : T.muted, letterSpacing: 0.3 }}>
              {f.count}
            </div>
          </div>
        ))}
      </div>

      {/* Files subhead */}
      <div style={{ padding: '14px 20px 4px' }}>
        <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.6, textTransform: 'uppercase', fontWeight: 500 }}>Files · 50</div>
      </div>

      {/* File list */}
      <div style={{ padding: '0 16px 16px' }}>
        {files.map((d, i) => (
          <div key={i} style={{
            display: 'flex', alignItems: 'center', gap: 12,
            padding: '10px 12px',
            background: d.selected ? T.ink : T.surface,
            color: d.selected ? T.paper : T.ink,
            border: `1px solid ${d.selected ? T.ink : T.hairlineCool}`,
            borderRadius: 12, marginBottom: 6,
          }}>
            <div style={{
              width: 18, height: 18, borderRadius: 5,
              border: `1.5px solid ${d.selected ? T.beam : T.paperEdge}`,
              background: d.selected ? T.beam : 'transparent',
              display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0,
            }}>
              {d.selected && <Icon name="check" size={12} color={T.ink} stroke={2.5} />}
            </div>
            <DocThumb w={36} h={46} type={d.thumb} pages={d.pages} />
            <div style={{ flex: 1, minWidth: 0 }}>
              <div style={{
                fontFamily: T.display, fontSize: 13, fontWeight: 600,
                overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap',
                letterSpacing: -0.1,
              }}>{d.name}</div>
              <div style={{
                fontFamily: T.mono, fontSize: 10,
                color: d.selected ? 'rgba(246,242,234,.55)' : T.muted, letterSpacing: 0.2, marginTop: 2,
              }}>{d.meta}</div>
            </div>
          </div>
        ))}
      </div>

      {/* Bottom action bar (sticky for selection mode) */}
      <div style={{
        position: 'sticky', bottom: 0, marginTop: 'auto',
        background: T.surface, borderTop: `1px solid ${T.hairlineCool}`,
        padding: '10px 16px',
        display: 'flex', alignItems: 'center', gap: 10,
      }}>
        <div style={{
          flex: 1, height: 44, borderRadius: 12,
          border: `1px solid ${T.hairlineCool}`,
          display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6,
        }}>
          <Icon name="folder" size={16} color={T.ink} />
          <span style={{ fontFamily: T.display, fontSize: 13, fontWeight: 600, color: T.ink }}>Move</span>
        </div>
        <div style={{
          flex: 1, height: 44, borderRadius: 12,
          background: T.ink, color: T.paper,
          display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6,
        }}>
          <Icon name="trash" size={16} color={T.danger} />
          <span style={{ fontFamily: T.display, fontSize: 13, fontWeight: 600, color: T.paper }}>Delete</span>
        </div>
      </div>
    </div>
  );
}

// ═══════════════════════════════════════════════════════════
// SCREEN 5 — SMART ORGANIZATION
// ═══════════════════════════════════════════════════════════
function SmartScreen() {
  const items = [
    { name: 'Scan_2026_05_18_09_12.pdf', detected: 'Invoice · Amazon EU',  folder: 'Invoices',  conf: 98, type: 'Invoice', thumb: 'invoice' },
    { name: 'Scan_2026_05_17_18_40.pdf', detected: 'Receipt · Edeka',      folder: 'Receipts',  conf: 96, type: 'Receipt', thumb: 'receipt' },
    { name: 'Scan_2026_05_17_17_02.pdf', detected: 'Contract · Lease',     folder: 'Contracts', conf: 91, type: 'Contract', thumb: 'contract' },
    { name: 'Scan_2026_05_16_14_28.pdf', detected: 'ID Card · Front',      folder: 'ID & Personal', conf: 99, type: 'ID', thumb: 'id' },
    { name: 'Scan_2026_05_15_11_05.pdf', detected: 'Letter · Tax Office',  folder: 'Letters',   conf: 74, type: 'Letter', thumb: 'letter' },
  ];
  return (
    <div style={{ background: T.paper, minHeight: '100%', display: 'flex', flexDirection: 'column' }}>
      <AppBar
        left={<IconBtn name="back" />}
        title="Smart Sort"
        right={<IconBtn name="settings" iconSize={18} />}
      />

      {/* Hero */}
      <div style={{ padding: '8px 20px 18px' }}>
        <div style={{
          display: 'inline-flex', alignItems: 'center', gap: 6, marginBottom: 10,
          padding: '4px 10px', borderRadius: 999,
          background: T.beamSoft, border: `1px solid ${T.beam}33`,
        }}>
          <Icon name="sparkles" size={12} color={T.beamDeep} fill />
          <span style={{ fontFamily: T.mono, fontSize: 10, color: T.beamInk, fontWeight: 600, letterSpacing: 0.4, textTransform: 'uppercase' }}>
            On-device AI
          </span>
        </div>
        <div style={{ fontFamily: T.display, fontSize: 24, fontWeight: 600, color: T.ink, letterSpacing: -0.6, lineHeight: 1.2 }}>
          7 documents ready<br/>
          <span style={{ color: T.muted }}>to be organized.</span>
        </div>
        <div style={{ fontFamily: T.display, fontSize: 13, color: T.muted, marginTop: 8, lineHeight: 1.4 }}>
          Each suggestion was matched on sender, layout and content. Tap to accept or change the folder.
        </div>
      </div>

      {/* Items */}
      <div style={{ padding: '0 16px', display: 'flex', flexDirection: 'column', gap: 8 }}>
        {items.map((it, i) => (
          <div key={i} style={{
            background: T.surface, borderRadius: 14,
            border: `1px solid ${T.hairlineCool}`,
            padding: 12,
          }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
              <DocThumb w={40} h={52} type={it.thumb} />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{
                  display: 'flex', alignItems: 'center', gap: 6, marginBottom: 4,
                }}>
                  <TypeBadge type={it.type} />
                  <div style={{ fontFamily: T.mono, fontSize: 9, color: it.conf >= 90 ? T.success : it.conf >= 80 ? T.beam : T.danger, fontWeight: 600, letterSpacing: 0.4 }}>
                    {it.conf}%
                  </div>
                </div>
                <div style={{
                  fontFamily: T.display, fontSize: 13, fontWeight: 600, color: T.ink,
                  overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap', letterSpacing: -0.1,
                }}>{it.detected}</div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 4, marginTop: 4 }}>
                  <Icon name="folder" size={11} color={T.muted} />
                  <span style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.2 }}>
                    → {it.folder}
                  </span>
                </div>
              </div>
            </div>
            {/* Inline actions */}
            <div style={{ display: 'flex', gap: 6, marginTop: 10 }}>
              <div style={{
                flex: 1, height: 32, borderRadius: 8,
                background: T.ink, color: T.paper,
                display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 4,
                fontFamily: T.display, fontSize: 12, fontWeight: 600,
              }}>
                <Icon name="check" size={14} color={T.beam} stroke={2.5} />
                Accept
              </div>
              <div style={{
                height: 32, padding: '0 12px', borderRadius: 8,
                background: T.paperDeep,
                display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 4,
                fontFamily: T.display, fontSize: 12, fontWeight: 500, color: T.inkSoft,
              }}>
                <Icon name="edit" size={12} color={T.inkSoft} />
                Change
              </div>
              <div style={{
                width: 32, height: 32, borderRadius: 8,
                background: T.paperDeep,
                display: 'flex', alignItems: 'center', justifyContent: 'center',
              }}>
                <Icon name="close" size={14} color={T.muted} />
              </div>
            </div>
          </div>
        ))}
      </div>

      {/* Settings toggle */}
      <div style={{ padding: '16px 16px 16px' }}>
        <div style={{
          background: T.surface, borderRadius: 14,
          border: `1px solid ${T.hairlineCool}`,
          padding: '14px 16px',
          display: 'flex', alignItems: 'center', gap: 12,
        }}>
          <Icon name="sparkles" size={18} color={T.beam} fill />
          <div style={{ flex: 1 }}>
            <div style={{ fontFamily: T.display, fontSize: 13, fontWeight: 600, color: T.ink, letterSpacing: -0.1 }}>
              Auto-sort new scans
            </div>
            <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.2, marginTop: 2 }}>
              Apply suggestions above 90% confidence
            </div>
          </div>
          {/* Toggle */}
          <div style={{
            width: 44, height: 24, borderRadius: 999, background: T.beam,
            padding: 2, display: 'flex', alignItems: 'center', justifyContent: 'flex-end',
          }}>
            <div style={{ width: 20, height: 20, borderRadius: '50%', background: '#fff', boxShadow: '0 1px 2px rgba(0,0,0,.2)' }}/>
          </div>
        </div>
      </div>

      {/* Apply-all sticky bar */}
      <div style={{
        position: 'sticky', bottom: 0, marginTop: 'auto',
        background: T.surface, borderTop: `1px solid ${T.hairlineCool}`,
        padding: '10px 16px',
      }}>
        <div style={{
          height: 48, borderRadius: 14,
          background: T.beam, color: T.ink,
          display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 8,
          boxShadow: '0 4px 12px rgba(200,138,61,.30)',
        }}>
          <Icon name="check" size={18} color={T.ink} stroke={2.5} />
          <span style={{ fontFamily: T.display, fontSize: 15, fontWeight: 600, color: T.ink, letterSpacing: -0.1 }}>
            Apply all 7 suggestions
          </span>
        </div>
      </div>
    </div>
  );
}

// ═══════════════════════════════════════════════════════════
// SCREEN 6 — PAYWALL / UPGRADE
// ═══════════════════════════════════════════════════════════
function PaywallScreen() {
  const features = [
    { label: 'Unlimited scans',                       free: '20/mo',    pro: true },
    { label: 'Smart Sort & document detection',       free: false,      pro: true },
    { label: 'OCR — searchable text in 40+ languages', free: false,      pro: true },
    { label: 'Sign & fill forms',                     free: false,      pro: true },
    { label: 'Cloud backup & cross-device sync',      free: false,      pro: true },
    { label: 'Batch export & multi-page merge',       free: 'basic',    pro: true },
    { label: 'Watermark-free exports',                free: false,      pro: true },
  ];
  return (
    <div style={{ background: T.paper, minHeight: '100%', display: 'flex', flexDirection: 'column', position: 'relative' }}>
      {/* Close */}
      <div style={{ padding: '12px 12px 0', display: 'flex', justifyContent: 'flex-end' }}>
        <IconBtn name="close" />
      </div>

      {/* Hero */}
      <div style={{ padding: '8px 24px 20px' }}>
        {/* Beam graphic */}
        <div style={{
          width: 64, height: 64, borderRadius: 16,
          background: T.ink, position: 'relative',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
          marginBottom: 18,
          boxShadow: '0 12px 30px rgba(15,26,35,.18)',
        }}>
          <div style={{
            position: 'absolute', inset: 12, background: T.beam, borderRadius: 8,
            clipPath: 'polygon(0 0, 100% 0, 100% 30%, 55% 100%, 0 100%)',
          }} />
          <div style={{
            position: 'absolute', top: -4, right: -4,
            width: 20, height: 20, borderRadius: 6, background: T.beam,
            display: 'flex', alignItems: 'center', justifyContent: 'center',
          }}>
            <Icon name="sparkles" size={11} color={T.ink} fill stroke={0} />
          </div>
        </div>
        <div style={{ fontFamily: T.mono, fontSize: 11, color: T.beamDeep, fontWeight: 600, letterSpacing: 0.8, textTransform: 'uppercase', marginBottom: 6 }}>
          BeamDocs Pro
        </div>
        <div style={{ fontFamily: T.display, fontSize: 30, fontWeight: 600, color: T.ink, letterSpacing: -0.8, lineHeight: 1.1 }}>
          The power tools<br/>
          for serious<br/>
          <span style={{ color: T.beam }}>paperwork.</span>
        </div>
      </div>

      {/* Comparison table */}
      <div style={{ padding: '0 16px' }}>
        <div style={{
          background: T.surface, borderRadius: 16,
          border: `1px solid ${T.hairlineCool}`, overflow: 'hidden',
        }}>
          {/* header row */}
          <div style={{
            display: 'grid', gridTemplateColumns: '1fr 64px 64px',
            padding: '10px 14px 8px',
            borderBottom: `1px solid ${T.hairlineCool}`,
          }}>
            <div />
            <div style={{ textAlign: 'center', fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.6, fontWeight: 500 }}>FREE</div>
            <div style={{ textAlign: 'center', fontFamily: T.mono, fontSize: 10, color: T.beamDeep, letterSpacing: 0.6, fontWeight: 600 }}>PRO</div>
          </div>
          {features.map((f, i) => (
            <div key={i} style={{
              display: 'grid', gridTemplateColumns: '1fr 64px 64px', alignItems: 'center',
              padding: '11px 14px',
              borderBottom: i < features.length - 1 ? `1px solid ${T.hairlineCool}` : 'none',
            }}>
              <div style={{ fontFamily: T.display, fontSize: 13, fontWeight: 500, color: T.ink, letterSpacing: -0.05, lineHeight: 1.3 }}>
                {f.label}
              </div>
              <div style={{ textAlign: 'center' }}>
                {f.free === false
                  ? <div style={{ display: 'inline-block', width: 12, height: 1.5, background: T.mutedSoft, borderRadius: 1 }}/>
                  : <span style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3 }}>{f.free}</span>}
              </div>
              <div style={{ textAlign: 'center' }}>
                {f.pro === true
                  ? <div style={{ display: 'inline-flex', alignItems: 'center', justifyContent: 'center', width: 20, height: 20, borderRadius: 6, background: T.beamSoft }}>
                      <Icon name="check" size={12} color={T.beamDeep} stroke={2.5} />
                    </div>
                  : <span style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3 }}>{f.pro}</span>}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Plan toggle */}
      <div style={{ padding: '20px 16px 0' }}>
        <div style={{
          background: T.paperDeep, borderRadius: 12, padding: 4,
          display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 4,
        }}>
          <div style={{
            height: 44, borderRadius: 9,
            display: 'flex', alignItems: 'center', justifyContent: 'center',
            fontFamily: T.display, fontSize: 13, fontWeight: 500, color: T.muted,
          }}>Monthly</div>
          <div style={{
            height: 44, borderRadius: 9, background: T.surface,
            display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 8,
            boxShadow: '0 1px 3px rgba(15,26,35,.08)',
            position: 'relative',
          }}>
            <span style={{ fontFamily: T.display, fontSize: 13, fontWeight: 600, color: T.ink }}>Yearly</span>
            <span style={{
              fontFamily: T.mono, fontSize: 9, color: T.beamInk, fontWeight: 600,
              background: T.beamSoft, padding: '2px 6px', borderRadius: 4, letterSpacing: 0.3,
            }}>SAVE 33%</span>
          </div>
        </div>
      </div>

      {/* Price summary */}
      <div style={{ padding: '16px 24px 16px' }}>
        <div style={{ display: 'flex', alignItems: 'baseline', gap: 6 }}>
          <span style={{ fontFamily: T.display, fontSize: 40, fontWeight: 700, color: T.ink, letterSpacing: -1.2, lineHeight: 1 }}>€4.99</span>
          <span style={{ fontFamily: T.display, fontSize: 14, color: T.muted }}>/ month</span>
        </div>
        <div style={{ fontFamily: T.mono, fontSize: 11, color: T.muted, letterSpacing: 0.2, marginTop: 4 }}>
          Billed annually at €59.99 · 7-day free trial
        </div>
      </div>

      {/* CTA + footer */}
      <div style={{ marginTop: 'auto', padding: '8px 16px 16px' }}>
        <div style={{
          height: 52, borderRadius: 14,
          background: T.ink, color: T.paper,
          display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 8,
          boxShadow: '0 6px 18px rgba(15,26,35,.18)',
        }}>
          <span style={{ fontFamily: T.display, fontSize: 15, fontWeight: 600, color: T.paper, letterSpacing: -0.1 }}>
            Start 7-day free trial
          </span>
          <Icon name="chev-r" size={16} color={T.beam} stroke={2.5} />
        </div>
        <div style={{
          display: 'flex', justifyContent: 'center', gap: 16, marginTop: 12,
          fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3,
        }}>
          <span>Restore</span>
          <span>·</span>
          <span>Terms</span>
          <span>·</span>
          <span>Privacy</span>
        </div>
      </div>
    </div>
  );
}

Object.assign(window, { FilesScreen, SmartScreen, PaywallScreen });
