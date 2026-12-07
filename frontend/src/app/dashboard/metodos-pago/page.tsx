'use client';

import React, { useState, useEffect, useMemo, useCallback } from 'react';
import {
  Plus,
  Search,
  Pencil,
  Ban,
  RotateCcw,
  CheckCircle2,
  AlertCircle,
  Loader2,
  CreditCard,
  RefreshCw,
} from 'lucide-react';
import RoleGuard from '@/components/auth/RoleGuard';
import { MetodoPagoItem, CreateMetodoPagoDTO } from '@/types';
import {
  validarFormulario,
  obligatorio,
  longitud,
  maxLongitud,
  patron,
  tieneErrores,
  sinError,
  procesarErrorApi,
  mensajeErrorApi,
  type ErroresFormulario,
} from '@/lib/validaciones';
import {
  getMetodosPago,
  createMetodoPago,
  updateMetodoPago,
  desactivarMetodoPago,
} from '@/services/metodoPagoService';

// Mismas reglas que MetodoPagoRequestDTO en el backend
const NOMBRE_PERMITIDO = /^[\p{L}0-9][\p{L}0-9 ./()-]*$/u;

const FORM_VACIO = { nombre: '', descripcion: '', activo: true };

export default function MetodosPagoPage() {
  const [metodos, setMetodos] = useState<MetodoPagoItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorCarga, setErrorCarga] = useState<string | null>(null);
  const [searchTerm, setSearchTerm] = useState('');

  const [viewMode, setViewMode] = useState<'list' | 'form'>('list');
  const [editing, setEditing] = useState<MetodoPagoItem | null>(null);
  const [formData, setFormData] = useState(FORM_VACIO);
  const [formErrors, setFormErrors] = useState<ErroresFormulario>({});
  const [saving, setSaving] = useState(false);
  const [cambiandoId, setCambiandoId] = useState<number | null>(null);

  const [toast, setToast] = useState<{ type: 'success' | 'error'; message: string } | null>(null);
  const showToast = (type: 'success' | 'error', message: string) => {
    setToast({ type, message });
    setTimeout(() => setToast(null), 4000);
  };

  const fetchMetodos = useCallback(async () => {
    setLoading(true);
    setErrorCarga(null);
    try {
      setMetodos(await getMetodosPago());
    } catch (err) {
      setErrorCarga(mensajeErrorApi(err, 'No se pudieron cargar los métodos de pago.'));
    } finally {
      setLoading(false);
    }
  }, []);

  // Carga inicial (los setState ocurren en el callback de la promesa, no en el cuerpo del efecto)
  useEffect(() => {
    let vigente = true;
    getMetodosPago()
      .then((lista) => vigente && setMetodos(lista))
      .catch((err) => vigente && setErrorCarga(mensajeErrorApi(err, 'No se pudieron cargar los métodos de pago.')))
      .finally(() => vigente && setLoading(false));
    return () => {
      vigente = false;
    };
  }, []);

  const filtrados = useMemo(() => {
    const term = searchTerm.trim().toLowerCase();
    if (!term) return metodos;
    return metodos.filter(
      (m) =>
        m.nombre.toLowerCase().includes(term) ||
        (m.descripcion || '').toLowerCase().includes(term)
    );
  }, [metodos, searchTerm]);

  const activos = metodos.filter((m) => m.activo !== false).length;

  const abrirNuevo = () => {
    setEditing(null);
    setFormData(FORM_VACIO);
    setFormErrors({});
    setViewMode('form');
  };

  const abrirEdicion = (m: MetodoPagoItem) => {
    setEditing(m);
    setFormData({ nombre: m.nombre, descripcion: m.descripcion || '', activo: m.activo !== false });
    setFormErrors({});
    setViewMode('form');
  };

  const validar = (): ErroresFormulario => {
    const errores = validarFormulario(formData, {
      nombre: [
        obligatorio('El nombre del método de pago es obligatorio.'),
        longitud(2, 50),
        patron(NOMBRE_PERMITIDO, 'Solo letras, números, espacios y los caracteres . / ( ) -'),
      ],
      descripcion: [maxLongitud(150)],
    });
    const nombre = formData.nombre.trim().replace(/\s+/g, ' ').toLowerCase();
    if (!errores.nombre && metodos.some((m) => m.id !== editing?.id && m.nombre.toLowerCase() === nombre)) {
      errores.nombre = 'Ya existe un método de pago con ese nombre.';
    }
    if (editing && editing.activo !== false && !formData.activo && activos <= 1) {
      errores.activo = 'Debe quedar al menos un método de pago activo.';
    }
    return errores;
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const errores = validar();
    setFormErrors(errores);
    if (tieneErrores(errores)) return;

    const dto: CreateMetodoPagoDTO = {
      nombre: formData.nombre.trim().replace(/\s+/g, ' '),
      descripcion: formData.descripcion.trim() || undefined,
      activo: formData.activo,
    };

    setSaving(true);
    try {
      if (editing) {
        await updateMetodoPago(editing.id, dto);
        showToast('success', `Método de pago "${dto.nombre}" actualizado.`);
      } else {
        await createMetodoPago(dto);
        showToast('success', `Método de pago "${dto.nombre}" registrado.`);
      }
      setViewMode('list');
      setEditing(null);
      await fetchMetodos();
    } catch (err) {
      const { campos, general } = procesarErrorApi(err, 'No se pudo guardar el método de pago.', {}, [
        'nombre',
        'descripcion',
      ]);
      setFormErrors(campos);
      showToast('error', general);
    } finally {
      setSaving(false);
    }
  };

  const handleToggle = async (m: MetodoPagoItem) => {
    const activar = m.activo === false;
    if (!activar && activos <= 1) {
      showToast('error', 'Debe quedar al menos un método de pago activo.');
      return;
    }
    setCambiandoId(m.id);
    try {
      if (activar) {
        await updateMetodoPago(m.id, { nombre: m.nombre, descripcion: m.descripcion, activo: true });
      } else {
        await desactivarMetodoPago(m.id);
      }
      showToast('success', `"${m.nombre}" ${activar ? 'activado' : 'desactivado'}.`);
      await fetchMetodos();
    } catch (err) {
      showToast('error', mensajeErrorApi(err, 'No se pudo cambiar el estado del método de pago.'));
    } finally {
      setCambiandoId(null);
    }
  };

  const inputClase = (campo: string) =>
    `w-full h-11 px-4 text-xs sm:text-sm text-slate-800 bg-white rounded-xl border focus:border-[#d946ef] focus:ring-4 focus:ring-fuchsia-100 outline-none transition-all ${
      formErrors[campo] ? 'border-red-500' : 'border-slate-200/90'
    }`;

  return (
    <RoleGuard allowedRoles={['ADMIN']}>
      <div className="space-y-6 pb-12">
        {toast && (
          <div
            role="status"
            className={`fixed bottom-6 right-6 z-50 px-4 py-3 rounded-2xl shadow-xl flex items-center gap-2.5 text-xs font-semibold text-white ${
              toast.type === 'success' ? 'bg-emerald-600' : 'bg-rose-600'
            }`}
          >
            {toast.type === 'success' ? (
              <CheckCircle2 className="size-4 shrink-0" />
            ) : (
              <AlertCircle className="size-4 shrink-0" />
            )}
            <span>{toast.message}</span>
          </div>
        )}

        {viewMode === 'list' && (
          <div className="bg-white rounded-3xl p-6 md:p-8 shadow-sm shadow-slate-200/50 border border-slate-100/60 space-y-6">
            <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
              <div>
                <h1 className="text-base md:text-lg font-bold text-slate-800 tracking-tight">
                  Métodos de Pago
                </h1>
                <p className="text-xs text-slate-500 mt-1">
                  Los métodos activos aparecen en el Punto de Venta. Desactivar uno no afecta las ventas ya registradas.
                </p>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={fetchMetodos}
                  title="Recargar"
                  className="p-2.5 rounded-xl border border-slate-200 text-slate-500 hover:bg-slate-50 cursor-pointer"
                >
                  <RefreshCw className={`size-4 ${loading ? 'animate-spin' : ''}`} />
                </button>
                <button
                  type="button"
                  onClick={abrirNuevo}
                  className="px-5 py-2.5 bg-gradient-to-r from-[#d946ef] to-[#c026d3] hover:from-[#c026d3] hover:to-[#a21caf] text-white font-bold text-xs uppercase tracking-wider rounded-xl shadow-md shadow-fuchsia-500/25 active:scale-[0.98] transition-all cursor-pointer flex items-center gap-1.5"
                >
                  <Plus className="size-4" />
                  <span>NUEVO MÉTODO</span>
                </button>
              </div>
            </div>

            <div className="relative max-w-sm">
              <Search className="size-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
              <input
                type="search"
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                placeholder="Buscar método de pago..."
                aria-label="Buscar método de pago"
                className="w-full h-10 pl-10 pr-4 text-xs text-slate-800 bg-slate-50 rounded-xl border border-slate-200 focus:border-[#d946ef] outline-none"
              />
            </div>

            {errorCarga && (
              <div className="flex items-center gap-2 text-xs text-rose-700 bg-rose-50 border border-rose-100 rounded-xl px-4 py-3">
                <AlertCircle className="size-4 shrink-0" />
                <span>{errorCarga}</span>
              </div>
            )}

            <div className="overflow-x-auto -mx-6 md:-mx-8 px-6 md:px-8">
              <table className="w-full text-left border-collapse min-w-[600px]">
                <thead>
                  <tr className="border-b border-slate-100 text-[10px] sm:text-[11px] font-bold uppercase tracking-wider text-slate-400">
                    <th className="py-3 px-3">MÉTODO</th>
                    <th className="py-3 px-3">DESCRIPCIÓN</th>
                    <th className="py-3 px-3 text-center">ESTADO</th>
                    <th className="py-3 px-3 text-right"></th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100/70 text-xs sm:text-sm">
                  {loading && metodos.length === 0 ? (
                    <tr>
                      <td colSpan={4} className="py-12 text-center text-slate-400">
                        <div className="flex items-center justify-center gap-2">
                          <Loader2 className="size-4 animate-spin text-[#c026d3]" />
                          <span>Cargando métodos de pago...</span>
                        </div>
                      </td>
                    </tr>
                  ) : filtrados.length === 0 ? (
                    <tr>
                      <td colSpan={4} className="py-12 text-center text-xs text-slate-400">
                        No se encontraron métodos de pago.
                      </td>
                    </tr>
                  ) : (
                    filtrados.map((m) => {
                      const activo = m.activo !== false;
                      return (
                        <tr key={m.id} className="hover:bg-slate-50/70 transition-colors">
                          <td className="py-4 px-3">
                            <div className="flex items-center gap-2.5 font-bold text-slate-800">
                              <span className="size-8 rounded-lg bg-fuchsia-50 text-[#c026d3] flex items-center justify-center shrink-0">
                                <CreditCard className="size-4" />
                              </span>
                              {m.nombre}
                            </div>
                          </td>
                          <td className="py-4 px-3 text-slate-500">{m.descripcion || '-'}</td>
                          <td className="py-4 px-3 text-center">
                            <span
                              className={`text-white font-bold text-[10px] px-3 py-1 rounded-md uppercase tracking-wider inline-block ${
                                activo ? 'bg-[#22c55e]' : 'bg-[#ef4444]'
                              }`}
                            >
                              {activo ? 'ACTIVO' : 'INACTIVO'}
                            </span>
                          </td>
                          <td className="py-4 px-3 text-right">
                            <div className="flex items-center justify-end gap-3 text-slate-500 text-xs font-semibold">
                              <button
                                type="button"
                                onClick={() => abrirEdicion(m)}
                                className="flex items-center gap-1 hover:text-slate-800 cursor-pointer"
                              >
                                <Pencil className="size-3.5" />
                                <span>Editar</span>
                              </button>
                              <button
                                type="button"
                                onClick={() => handleToggle(m)}
                                disabled={cambiandoId === m.id}
                                className={`flex items-center gap-1 cursor-pointer disabled:opacity-50 ${
                                  activo ? 'hover:text-rose-600' : 'text-emerald-600 hover:text-emerald-700'
                                }`}
                              >
                                {cambiandoId === m.id ? (
                                  <Loader2 className="size-3.5 animate-spin" />
                                ) : activo ? (
                                  <Ban className="size-3.5" />
                                ) : (
                                  <RotateCcw className="size-3.5" />
                                )}
                                <span>{activo ? 'Desactivar' : 'Activar'}</span>
                              </button>
                            </div>
                          </td>
                        </tr>
                      );
                    })
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {viewMode === 'form' && (
          <div className="bg-white rounded-3xl p-6 md:p-8 shadow-sm shadow-slate-200/50 border border-slate-100/60 space-y-6">
            <h2 className="text-base md:text-lg font-bold text-slate-800 tracking-tight">
              {editing ? 'Editar Método de Pago' : 'Nuevo Método de Pago'}
            </h2>

            <form onSubmit={handleSave} noValidate className="space-y-5 max-w-2xl">
              <div className="space-y-1.5">
                <label htmlFor="mp-nombre" className="block text-xs font-bold text-slate-700">
                  Nombre <span className="text-rose-500">*</span>
                </label>
                <input
                  id="mp-nombre"
                  type="text"
                  maxLength={50}
                  value={formData.nombre}
                  onChange={(e) => {
                    setFormData({ ...formData, nombre: e.target.value });
                    setFormErrors((prev) => sinError(prev, 'nombre'));
                  }}
                  placeholder="Ej: Transferencia BCP"
                  className={inputClase('nombre')}
                />
                {formErrors.nombre && <p className="text-xs text-red-600">{formErrors.nombre}</p>}
              </div>

              <div className="space-y-1.5">
                <label htmlFor="mp-descripcion" className="block text-xs font-bold text-slate-700">
                  Descripción
                </label>
                <textarea
                  id="mp-descripcion"
                  rows={3}
                  maxLength={150}
                  value={formData.descripcion}
                  onChange={(e) => {
                    setFormData({ ...formData, descripcion: e.target.value });
                    setFormErrors((prev) => sinError(prev, 'descripcion'));
                  }}
                  placeholder="Ej: Cuenta corriente soles 191-xxxxxxx"
                  className={`w-full p-4 text-xs sm:text-sm text-slate-800 bg-white rounded-xl border focus:border-[#d946ef] focus:ring-4 focus:ring-fuchsia-100 outline-none transition-all resize-none ${
                    formErrors.descripcion ? 'border-red-500' : 'border-slate-200/90'
                  }`}
                />
                <div className="flex justify-between">
                  {formErrors.descripcion ? (
                    <p className="text-xs text-red-600">{formErrors.descripcion}</p>
                  ) : (
                    <span />
                  )}
                  <span className="text-[10px] text-slate-400">{formData.descripcion.length}/150</span>
                </div>
              </div>

              <div className="pt-1 space-y-1">
                <label className="flex items-center gap-2 cursor-pointer select-none">
                  <input
                    type="checkbox"
                    checked={formData.activo}
                    onChange={(e) => {
                      setFormData({ ...formData, activo: e.target.checked });
                      setFormErrors((prev) => sinError(prev, 'activo'));
                    }}
                    className="size-4.5 rounded border-slate-300 text-[#c026d3] focus:ring-fuchsia-400 cursor-pointer"
                  />
                  <span className="text-xs font-semibold text-slate-700">Disponible en el Punto de Venta</span>
                </label>
                {formErrors.activo && <p className="text-xs text-red-600">{formErrors.activo}</p>}
              </div>

              <div className="flex items-center gap-3 pt-4">
                <button
                  type="submit"
                  disabled={saving}
                  className="px-8 py-3 bg-gradient-to-r from-[#d946ef] to-[#c026d3] hover:from-[#c026d3] hover:to-[#a21caf] text-white font-bold text-xs uppercase tracking-wider rounded-xl shadow-md shadow-fuchsia-500/25 active:scale-[0.98] transition-all cursor-pointer flex items-center gap-2 disabled:opacity-50"
                >
                  {saving && <Loader2 className="size-4 animate-spin text-white" />}
                  <span>GUARDAR</span>
                </button>
                <button
                  type="button"
                  onClick={() => setViewMode('list')}
                  className="px-7 py-3 rounded-xl border border-slate-300/80 hover:bg-slate-50 text-slate-700 font-bold text-xs uppercase tracking-wider transition-all cursor-pointer"
                >
                  CANCELAR
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
    </RoleGuard>
  );
}
