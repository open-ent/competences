import { useEffect, useId, useRef, useState } from "react";
import { createPortal } from "react-dom";

/** Minuscules sans accents : « Mendès » retrouve « MENDES ». */
const fold = (t: string) => t.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();

export interface Option {
  value: string;
  label: string;
}

/**
 * Liste déroulante avec saisie libre : on tape une partie du libellé (nom, numéro UAI…, par mots, sans tenir compte des
 * accents ni de la casse) et la liste sous le champ se réduit ; cliquer une ligne, ou Entrée sur la ligne en
 * surbrillance, valide le choix. Prévue pour les listes longues (tous les établissements d'un super-administrateur),
 * triées par ordre alphabétique. La liste est dessinée ici (et non par le navigateur) : elle reste collée sous le champ,
 * sur fond opaque, avec sa propre hauteur et son défilement.
 */
export const SearchableSelect = ({ id, label, value, onChange, options, placeholder, hint }: { id?: string; label?: string; value: string; onChange: (v: string) => void; options: Option[]; placeholder?: string; hint?: string }) => {
  const listId = useId();
  const sorted = [...options].sort((a, b) => a.label.localeCompare(b.label, "fr", { sensitivity: "base" }));
  const labelOf = (v: string) => options.find((o) => o.value === v)?.label ?? "";
  const [text, setText] = useState(labelOf(value));
  const [typing, setTyping] = useState(false);
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(0);
  const activeRef = useRef<HTMLLIElement | null>(null);
  const inputRef = useRef<HTMLInputElement | null>(null);
  const [rect, setRect] = useState<{ left: number; top: number; width: number } | null>(null);
  useEffect(() => setText(labelOf(value)), [value, options.length]); // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => {
    if (open) activeRef.current?.scrollIntoView({ block: "nearest" });
  }, [open, active]);
  // La liste est dessinée dans <body>, en position fixe sous le champ : un conteneur de page à hauteur limitée ou en
  // `overflow: hidden` (ex. l'accueil de Compétences) ne peut donc pas la rogner. On suit le champ au défilement.
  useEffect(() => {
    if (!open) return;
    const place = () => {
      const r = inputRef.current?.getBoundingClientRect();
      if (r) setRect({ left: r.left, top: r.bottom, width: r.width });
    };
    place();
    window.addEventListener("scroll", place, true);
    window.addEventListener("resize", place);
    return () => {
      window.removeEventListener("scroll", place, true);
      window.removeEventListener("resize", place);
    };
  }, [open]);

  // Recherche par mots : tous les mots tapés doivent figurer dans le libellé, dans n'importe quel ordre.
  const words = fold(text.trim()).split(/\s+/).filter(Boolean);
  const shown = typing && words.length > 0 ? sorted.filter((o) => words.every((w) => fold(o.label).includes(w))) : sorted;
  const choose = (o: Option) => {
    onChange(o.value);
    setText(o.label);
    setTyping(false);
    setOpen(false);
  };

  return (
    <div style={{ position: "relative" }}>
      {label && (
        <label htmlFor={id} className="form-label">
          {label}
        </label>
      )}
      <input
        id={id}
        ref={inputRef}
        className="form-control"
        type="text"
        role="combobox"
        aria-expanded={open}
        aria-controls={listId}
        aria-autocomplete="list"
        autoComplete="off"
        value={text}
        placeholder={placeholder}
        onFocus={(e) => {
          setTyping(false);
          setActive(Math.max(0, sorted.findIndex((o) => o.value === value)));
          setOpen(true);
          e.target.select();
        }}
        // Le champ garde le focus après un choix : un clic doit rouvrir la liste (onFocus ne se redéclenche pas).
        onClick={(e) => {
          if (!open) {
            setActive(Math.max(0, sorted.findIndex((o) => o.value === value)));
            setOpen(true);
            e.currentTarget.select();
          }
        }}
        onChange={(e) => {
          setText(e.target.value);
          setTyping(true);
          setActive(0);
          setOpen(true);
        }}
        onBlur={() => {
          setOpen(false);
          setTyping(false);
          setText(labelOf(value));
        }}
        onKeyDown={(e) => {
          if (e.key === "ArrowDown") {
            e.preventDefault();
            setOpen(true);
            setActive((a) => Math.min(a + 1, shown.length - 1));
          } else if (e.key === "ArrowUp") {
            e.preventDefault();
            setActive((a) => Math.max(a - 1, 0));
          } else if (e.key === "Enter" && open && shown[active]) {
            e.preventDefault();
            choose(shown[active]);
          } else if (e.key === "Escape") {
            setOpen(false);
          }
        }}
        data-vsco-structure
      />
      {open && rect && createPortal(
        <ul id={listId} role="listbox" className="list-group shadow" style={{ position: "fixed", left: rect.left, top: rect.top + 2, width: rect.width, zIndex: 2000, maxHeight: 320, overflowY: "auto", backgroundColor: "#fff", border: "1px solid rgba(0,0,0,.2)", borderRadius: 4 }}>
          {shown.length === 0 && <li className="list-group-item text-muted">—</li>}
          {shown.map((o, i) => (
            <li
              key={o.value}
              role="option"
              aria-selected={o.value === value}
              ref={i === active ? activeRef : undefined}
              className={`list-group-item list-group-item-action${i === active ? " active" : ""}`}
              style={{ cursor: "pointer", backgroundColor: i === active ? undefined : "#fff" }}
              onMouseDown={(e) => {
                e.preventDefault();
                choose(o);
              }}
              onMouseEnter={() => setActive(i)}
            >
              {o.label}
            </li>
          ))}
        </ul>,
        document.body,
      )}
      {hint && <div className="form-text text-muted">{hint}</div>}
    </div>
  );
};
