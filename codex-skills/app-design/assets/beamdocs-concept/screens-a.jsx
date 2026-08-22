// BeamDocs — Screens 1-3: Home, Scan, Document Detail

// ═══════════════════════════════════════════════════════════
// SCREEN 1 — HOME / DASHBOARD
// ═══════════════════════════════════════════════════════════
function HomeScreen() {
  const quickActions = [
    { id: 'scan',    icon: 'scan',     label: 'Scan' },
    { id: 'id',      icon: 'idcard',   label: 'ID Card' },
    { id: 'receipt', icon: 'receipt',  label: 'Receipt' },
    { id: 'import',  icon: 'import',   label: 'Import' },
  ];
  const recent = [
    { name: 'Invoice_Amazon_Mar.pdf',  meta: '3 pages · 421 KB',  date: 'Today, 09:12',     type: 'Invoice',  thumb: 'invoice', pages: 3 },
    { name: 'Rental_Contract_2026.pdf', meta: '11 pages · 2.4 MB', date: 'Yesterday, 18:40', type: 'Contract', thumb: 'contract', pages: 11 },
    { name: 'Grocery_Receipt_Edeka.pdf', meta: '1 page · 88 KB',   date: 'Yesterday, 17:02', type: 'Receipt',  thumb: 'receipt', pages: 1 },
  ];
  const folders = [
    { name: 'Receipts',  count: 24, size: '4.2 MB',  color: T.beam },
    { name: 'Invoices',  count: 12, size: '9.8 MB',  color: T.info },
    { name: 'ID & Personal', count: 6, size: '1.1 MB',  color: T.success },
    { name: 'Contracts', count: 8,  size: '14.0 MB', color: T.inkSoft },
  ];
  return (
    <div style={{ background: T.paper, minHeight: '100%', display: 'flex', flexDirection: 'column', position: 'relative' }}>
      {/* Top bar — wordmark + actions */}
      <div style={{ display: 'flex', alignItems: 'center', padding: '12px 16px 8px', gap: 8 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8, flex: 1 }}>
          <div style={{
            width: 26, height: 26, borderRadius: 7,
            background: T.ink, display: 'flex', alignItems: 'center', justifyContent: 'center',
            position: 'relative',
          }}>
            <div style={{
              position: 'absolute', top: 5, left: 5, right: 5, bottom: 5,
              background: T.beam, borderRadius: 3,
              clipPath: 'polygon(0 0, 100% 0, 100% 35%, 60% 100%, 0 100%)',
            }} />
          </div>
          <div style={{ fontFamily: T.display, fontSize: 16, fontWeight: 600, color: T.ink, letterSpacing: -0.3 }}>BeamDocs</div>
        </div>
        <IconBtn name="search" />
        <div style={{
          width: 32, height: 32, borderRadius: '50%', background: T.beamSoft,
          display: 'flex', alignItems: 'center', justifyContent: 'center',
          fontFamily: T.display, fontSize: 13, fontWeight: 600, color: T.beamInk,
        }}>L</div>
      </div>

      {/* Page title */}
      <div style={{ padding: '12px 20px 4px' }}>
        <div style={{ fontFamily: T.mono, fontSize: 11, color: T.muted, letterSpacing: 0.5, textTransform: 'uppercase', marginBottom: 4 }}>Wednesday, 20 May</div>
        <div style={{ fontFamily: T.display, fontSize: 30, fontWeight: 600, color: T.ink, letterSpacing: -0.8, lineHeight: 1.1 }}>
          50 documents,<br/>
          <span style={{ color: T.muted }}>4.2 GB free</span>
        </div>
      </div>

      {/* Quick actions */}
      <div style={{ padding: '20px 16px 4px' }}>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 8 }}>
          {quickActions.map((a, i) => (
            <div key={a.id} style={{
              background: i === 0 ? T.ink : T.surface,
              border: i === 0 ? `1px solid ${T.ink}` : `1px solid ${T.hairlineCool}`,
              borderRadius: 14, padding: '14px 8px',
              display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8,
              cursor: 'pointer',
            }}>
              <div style={{
                width: 32, height: 32, borderRadius: 8,
                background: i === 0 ? T.beam : T.paperDeep,
                display: 'flex', alignItems: 'center', justifyContent: 'center',
              }}>
                <Icon name={a.icon} size={18} color={i === 0 ? T.ink : T.inkSoft} stroke={2} />
              </div>
              <div style={{
                fontFamily: T.display, fontSize: 12, fontWeight: 500,
                color: i === 0 ? T.paper : T.ink,
              }}>{a.label}</div>
            </div>
          ))}
        </div>
      </div>

      {/* Recent section */}
      <div style={{ padding: '20px 20px 0' }}>
        <SectionHeader title="Recent" count="50" action="See all" />
        <div style={{ display: 'flex', flexDirection: 'column', gap: 4, marginTop: 4 }}>
          {recent.map((d, i) => (
            <div key={i} style={{
              display: 'flex', alignItems: 'center', gap: 14,
              padding: '12px 12px', background: T.surface,
              borderRadius: 12, border: `1px solid ${T.hairlineCool}`,
            }}>
              <DocThumb w={44} h={56} type={d.thumb} pages={d.pages} />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{
                  fontFamily: T.display, fontSize: 14, fontWeight: 600, color: T.ink,
                  overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap',
                  letterSpacing: -0.1,
                }}>{d.name}</div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginTop: 4 }}>
                  <TypeBadge type={d.type} />
                  <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.2 }}>{d.meta}</div>
                </div>
              </div>
              <Icon name="more-v" size={18} color={T.mutedSoft} />
            </div>
          ))}
        </div>
      </div>

      {/* Folders section */}
      <div style={{ padding: '20px 20px 100px' }}>
        <SectionHeader title="Folders" count="6" action="Manage" />
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10, marginTop: 4 }}>
          {folders.map((f, i) => (
            <div key={i} style={{
              padding: '14px', background: T.surface,
              borderRadius: 12, border: `1px solid ${T.hairlineCool}`,
            }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                <div style={{
                  width: 32, height: 32, borderRadius: 8,
                  background: `${f.color}1A`,
                  display: 'flex', alignItems: 'center', justifyContent: 'center',
                }}>
                  <Icon name="folder-fill" size={18} color={f.color} />
                </div>
                <Icon name="chev-r" size={14} color={T.mutedSoft} />
              </div>
              <div style={{ fontFamily: T.display, fontSize: 14, fontWeight: 600, color: T.ink, marginTop: 12, letterSpacing: -0.1 }}>{f.name}</div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3, marginTop: 2 }}>
                {f.count} files · {f.size}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* FAB */}
      <div style={{
        position: 'absolute', bottom: 90, right: 20,
        width: 60, height: 60, borderRadius: 18,
        background: T.beam, display: 'flex', alignItems: 'center', justifyContent: 'center',
        boxShadow: '0 8px 20px rgba(200,138,61,.40), 0 2px 4px rgba(15,26,35,.1)',
      }}>
        <Icon name="scan" size={26} color={T.ink} stroke={2.2} />
      </div>

      {/* Bottom nav anchored */}
      <div style={{ position: 'sticky', bottom: 0, marginTop: 'auto' }}>
        <BottomNav active="home" />
      </div>
    </div>
  );
}

// ═══════════════════════════════════════════════════════════
// SCREEN 2 — SCAN / CAMERA
// ═══════════════════════════════════════════════════════════
function ScanScreen() {
  return (
    <div style={{
      background: '#0A1218', minHeight: '100%', position: 'relative',
      display: 'flex', flexDirection: 'column', color: '#fff', overflow: 'hidden',
    }}>
      {/* Top bar */}
      <div style={{
        display: 'flex', alignItems: 'center', padding: '12px 12px',
        background: 'linear-gradient(180deg, rgba(0,0,0,.5) 0%, transparent 100%)',
        position: 'absolute', top: 0, left: 0, right: 0, zIndex: 2,
      }}>
        <IconBtn name="close" color="#fff" />
        <div style={{ flex: 1 }}/>
        <div style={{ display: 'flex', gap: 4 }}>
          <IconBtn name="flash" color="#fff" />
          <IconBtn name="grid" color="#fff" />
          <IconBtn name="more-v" color="#fff" />
        </div>
      </div>

      {/* Viewfinder */}
      <div style={{
        flex: 1, position: 'relative',
        background: 'radial-gradient(ellipse at center, #1a2632 0%, #0A1218 90%)',
        display: 'flex', alignItems: 'center', justifyContent: 'center',
      }}>
        {/* Detected document rectangle */}
        <div style={{
          width: 240, height: 320, position: 'relative',
          background: 'rgba(200,138,61,.06)',
          border: '1.5px solid rgba(200,138,61,.55)',
          borderRadius: 4,
          transform: 'rotate(-2deg)',
        }}>
          {/* corner brackets */}
          {[
            { top: -3, left: -3, borderTop: `3px solid ${T.beam}`, borderLeft: `3px solid ${T.beam}` },
            { top: -3, right: -3, borderTop: `3px solid ${T.beam}`, borderRight: `3px solid ${T.beam}` },
            { bottom: -3, left: -3, borderBottom: `3px solid ${T.beam}`, borderLeft: `3px solid ${T.beam}` },
            { bottom: -3, right: -3, borderBottom: `3px solid ${T.beam}`, borderRight: `3px solid ${T.beam}` },
          ].map((s, i) => (
            <div key={i} style={{ position: 'absolute', width: 22, height: 22, ...s }} />
          ))}
          {/* faux paper content lines */}
          <div style={{ padding: 22, display: 'flex', flexDirection: 'column', gap: 8 }}>
            <div style={{ height: 8, width: '60%', background: 'rgba(255,255,255,.08)', borderRadius: 1 }}/>
            <div style={{ height: 4, width: '85%', background: 'rgba(255,255,255,.06)', borderRadius: 1, marginTop: 12 }}/>
            <div style={{ height: 4, width: '95%', background: 'rgba(255,255,255,.06)', borderRadius: 1 }}/>
            <div style={{ height: 4, width: '70%', background: 'rgba(255,255,255,.06)', borderRadius: 1 }}/>
            <div style={{ height: 4, width: '90%', background: 'rgba(255,255,255,.06)', borderRadius: 1 }}/>
          </div>
        </div>

        {/* Auto-capture indicator */}
        <div style={{
          position: 'absolute', top: 80, left: '50%', transform: 'translateX(-50%)',
          background: 'rgba(15,26,35,.85)', backdropFilter: 'blur(8px)',
          padding: '8px 14px', borderRadius: 999,
          display: 'flex', alignItems: 'center', gap: 8,
          border: `1px solid rgba(200,138,61,.3)`,
        }}>
          <div style={{
            width: 6, height: 6, borderRadius: '50%',
            background: T.beam, boxShadow: `0 0 8px ${T.beam}`,
          }} />
          <div style={{ fontFamily: T.display, fontSize: 12, fontWeight: 500, color: '#fff' }}>
            Document found · auto-capturing in 2s
          </div>
        </div>
      </div>

      {/* Mode chips */}
      <div style={{
        position: 'absolute', bottom: 178, left: 0, right: 0,
        display: 'flex', justifyContent: 'center', gap: 6, padding: '0 16px',
        zIndex: 2,
      }}>
        {[
          { id: 'auto', label: 'Auto', active: true },
          { id: 'manual', label: 'Manual' },
          { id: 'multi', label: 'Multi-page' },
          { id: 'id', label: 'ID Card' },
        ].map(m => (
          <div key={m.id} style={{
            height: 30, padding: '0 14px', borderRadius: 999,
            display: 'flex', alignItems: 'center',
            background: m.active ? T.beam : 'rgba(255,255,255,.10)',
            color: m.active ? T.ink : '#fff',
            border: m.active ? 'none' : '1px solid rgba(255,255,255,.15)',
            fontFamily: T.display, fontSize: 12, fontWeight: m.active ? 600 : 500,
          }}>{m.label}</div>
        ))}
      </div>

      {/* Bottom controls */}
      <div style={{
        height: 140, background: '#0A1218',
        display: 'flex', alignItems: 'center', justifyContent: 'space-between',
        padding: '0 28px', position: 'relative', zIndex: 2,
      }}>
        {/* Gallery thumb */}
        <div style={{
          width: 48, height: 48, borderRadius: 10,
          background: T.surface, position: 'relative',
          border: `2px solid rgba(255,255,255,.2)`,
          overflow: 'hidden',
        }}>
          <div style={{ padding: 6, display: 'flex', flexDirection: 'column', gap: 2 }}>
            <div style={{ height: 2, background: T.paperEdge, borderRadius: 1, width: '70%' }}/>
            <div style={{ height: 2, background: T.paperEdge, borderRadius: 1 }}/>
            <div style={{ height: 2, background: T.paperEdge, borderRadius: 1, width: '80%' }}/>
            <div style={{ height: 2, background: T.paperEdge, borderRadius: 1, width: '50%' }}/>
          </div>
        </div>

        {/* Shutter */}
        <div style={{
          width: 78, height: 78, borderRadius: '50%',
          border: `3px solid ${T.beam}`, padding: 6,
          display: 'flex', alignItems: 'center', justifyContent: 'center',
        }}>
          <div style={{
            width: '100%', height: '100%', borderRadius: '50%',
            background: '#fff',
          }} />
        </div>

        {/* Page count badge */}
        <div style={{
          minWidth: 48, height: 48, borderRadius: 10,
          background: 'rgba(255,255,255,.08)',
          border: `1px solid rgba(255,255,255,.12)`,
          display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center',
          padding: '0 8px',
        }}>
          <div style={{ fontFamily: T.display, fontSize: 16, fontWeight: 600, color: '#fff', lineHeight: 1 }}>0</div>
          <div style={{ fontFamily: T.mono, fontSize: 8, color: 'rgba(255,255,255,.55)', letterSpacing: 0.5, marginTop: 2 }}>PAGES</div>
        </div>
      </div>
    </div>
  );
}

// ═══════════════════════════════════════════════════════════
// SCREEN 3 — DOCUMENT DETAIL
// ═══════════════════════════════════════════════════════════
function DocDetailScreen() {
  const actions = [
    { icon: 'share',   label: 'Share' },
    { icon: 'download',label: 'Export' },
    { icon: 'print',   label: 'Print' },
    { icon: 'sign',    label: 'Sign' },
    { icon: 'ocr',     label: 'OCR' },
    { icon: 'trash',   label: 'Delete', danger: true },
  ];
  return (
    <div style={{ background: T.paper, minHeight: '100%', display: 'flex', flexDirection: 'column' }}>
      {/* Top bar */}
      <div style={{
        display: 'flex', alignItems: 'center', padding: '12px 8px 8px',
        gap: 4,
      }}>
        <IconBtn name="back" />
        <div style={{ flex: 1, minWidth: 0, padding: '0 4px' }}>
          <div style={{
            fontFamily: T.display, fontSize: 15, fontWeight: 600, color: T.ink,
            overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap',
            letterSpacing: -0.1,
          }}>Invoice_Amazon_Mar.pdf</div>
          <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3, marginTop: 1 }}>
            3 pages · 421 KB · Mar 12, 2026
          </div>
        </div>
        <IconBtn name="edit" iconSize={18} />
        <IconBtn name="more-v" iconSize={18} />
      </div>

      {/* Type chip */}
      <div style={{ padding: '4px 16px 12px', display: 'flex', gap: 6, alignItems: 'center' }}>
        <div style={{
          display: 'inline-flex', alignItems: 'center', gap: 6,
          height: 24, padding: '0 10px', borderRadius: 999,
          background: T.beamSoft, border: `1px solid ${T.beam}33`,
        }}>
          <Icon name="sparkles" size={12} color={T.beamDeep} fill />
          <span style={{ fontFamily: T.display, fontSize: 11, fontWeight: 600, color: T.beamInk, letterSpacing: 0.2 }}>
            Invoice
          </span>
          <span style={{ fontFamily: T.mono, fontSize: 10, color: T.beamDeep, letterSpacing: 0.3 }}>
            98%
          </span>
        </div>
        <div style={{
          height: 24, padding: '0 10px', borderRadius: 999,
          background: T.surface, border: `1px solid ${T.hairlineCool}`,
          display: 'inline-flex', alignItems: 'center', gap: 6,
        }}>
          <Icon name="folder" size={12} color={T.muted} />
          <span style={{ fontFamily: T.display, fontSize: 11, fontWeight: 500, color: T.inkSoft }}>
            Invoices
          </span>
        </div>
      </div>

      {/* Preview */}
      <div style={{ padding: '0 28px', position: 'relative', display: 'flex', justifyContent: 'center' }}>
        {/* page shadow stack */}
        <div style={{
          position: 'absolute', top: 6, left: '50%', transform: 'translateX(calc(-50% + 6px)) rotate(2deg)',
          width: 'min(220px, 80%)', height: 280,
          background: T.surface, borderRadius: 4, opacity: 0.5,
          boxShadow: '0 1px 0 #d8d2c4',
        }}/>
        <div style={{
          position: 'absolute', top: 3, left: '50%', transform: 'translateX(calc(-50% + 3px)) rotate(-1deg)',
          width: 'min(220px, 80%)', height: 280,
          background: T.surface, borderRadius: 4, opacity: 0.7,
          boxShadow: '0 1px 0 #d8d2c4',
        }}/>
        <div style={{
          width: 'min(220px, 80%)', height: 280, background: T.surface, borderRadius: 4,
          boxShadow: '0 1px 0 #d8d2c4, 0 8px 30px rgba(15,26,35,.10)',
          padding: '24px 22px', position: 'relative', zIndex: 1,
        }}>
          {/* Faux invoice content */}
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 18 }}>
            <div>
              <div style={{ fontFamily: T.display, fontSize: 14, fontWeight: 700, color: T.ink, letterSpacing: -0.2 }}>INVOICE</div>
              <div style={{ fontFamily: T.mono, fontSize: 7, color: T.muted, marginTop: 2, letterSpacing: 0.4 }}>#AMZN-3429-A</div>
            </div>
            <div style={{ width: 28, height: 28, background: T.paperDeep, borderRadius: 4 }}/>
          </div>
          {[0.4, 0.7].map((w, i) => (
            <div key={i} style={{ height: 3, width: `${w * 100}%`, background: T.paperEdge, borderRadius: 1, marginBottom: 4 }}/>
          ))}
          <div style={{ height: 1, background: T.paperEdge, margin: '14px 0' }}/>
          {[0.9, 0.95, 0.85, 0.9, 0.7, 0.95].map((w, i) => (
            <div key={i} style={{ height: 3, width: `${w * 100}%`, background: T.paperEdge, borderRadius: 1, marginBottom: 6 }}/>
          ))}
          <div style={{ height: 1, background: T.paperEdge, margin: '14px 0' }}/>
          <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 12 }}>
            <div style={{ height: 4, width: 35, background: T.paperEdge, borderRadius: 1 }}/>
            <div style={{ height: 5, width: 50, background: T.ink, borderRadius: 1 }}/>
          </div>
        </div>
      </div>

      {/* Page thumbs */}
      <div style={{
        display: 'flex', justifyContent: 'center', gap: 6, padding: '16px 16px 4px',
      }}>
        {[1, 2, 3].map(p => (
          <div key={p} style={{
            display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 4,
          }}>
            <div style={{
              width: 32, height: 42, background: T.surface, borderRadius: 3,
              border: p === 1 ? `2px solid ${T.beam}` : `1px solid ${T.paperEdge}`,
              padding: '4px 3px', display: 'flex', flexDirection: 'column', gap: 1.5,
            }}>
              {[0.5, 0.7, 0.6, 0.4, 0.7].map((w, i) => (
                <div key={i} style={{ height: 1, width: `${w * 100}%`, background: T.paperEdge }}/>
              ))}
            </div>
            <div style={{ fontFamily: T.mono, fontSize: 9, color: p === 1 ? T.beamInk : T.muted, fontWeight: 500 }}>{p}</div>
          </div>
        ))}
      </div>

      {/* Suggested action card */}
      <div style={{ padding: '16px 16px 12px' }}>
        <div style={{
          padding: 14, background: T.ink, borderRadius: 14,
          display: 'flex', alignItems: 'center', gap: 12,
        }}>
          <div style={{
            width: 36, height: 36, borderRadius: 10, background: 'rgba(200,138,61,.18)',
            display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0,
          }}>
            <Icon name="sparkles" size={18} color={T.beam} fill />
          </div>
          <div style={{ flex: 1, minWidth: 0 }}>
            <div style={{ fontFamily: T.display, fontSize: 13, fontWeight: 600, color: T.paper, letterSpacing: -0.1 }}>
              Suggested: Invoices folder
            </div>
            <div style={{ fontFamily: T.mono, fontSize: 10, color: 'rgba(246,242,234,.55)', marginTop: 2, letterSpacing: 0.2 }}>
              Detected sender: Amazon EU
            </div>
          </div>
          <div style={{
            height: 32, padding: '0 14px', borderRadius: 999,
            background: T.beam, color: T.ink,
            fontFamily: T.display, fontSize: 12, fontWeight: 600,
            display: 'flex', alignItems: 'center',
          }}>Move</div>
        </div>
      </div>

      {/* Action grid */}
      <div style={{ padding: '8px 16px 16px' }}>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
          {actions.map((a, i) => (
            <div key={i} style={{
              padding: '14px 8px', background: T.surface,
              borderRadius: 12, border: `1px solid ${T.hairlineCool}`,
              display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8,
            }}>
              <Icon name={a.icon} size={20} color={a.danger ? T.danger : T.ink} />
              <div style={{
                fontFamily: T.display, fontSize: 12, fontWeight: 500,
                color: a.danger ? T.danger : T.inkSoft,
              }}>{a.label}</div>
            </div>
          ))}
        </div>
      </div>

      <div style={{ marginTop: 'auto' }}>
        <BottomNav active="files" />
      </div>
    </div>
  );
}

Object.assign(window, { HomeScreen, ScanScreen, DocDetailScreen });
