'use client';

import React, { useState, useEffect } from 'react';
import {
  User,
  Sparkles,
  Loader2,
  AlertCircle,
  CheckCircle2,
  CreditCard,
  Phone,
  Mail,
  MapPin,
  HeartHandshake,
} from 'lucide-react';
import { Cliente, CreateClienteDTO, UpdateClienteDTO, TipoCliente } from '@/types';
import { createCliente, updateCliente } from '@/services/clienteService';
import { AppDrawer } from '@/components/common/AppDrawer';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Switch } from '@/components/ui/switch';
import {
  validarFormulario,
  obligatorio,
  longitud,
  maxLongitud,
  patron,
  dni,
  ruc,
  email as validarEmail,
  telefono as validarTelefono,
  tieneErrores,
  procesarErrorApi,
} from '@/lib/validaciones';

interface ClienteModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSubmitSuccess: () => void;
  clienteToEdit?: Cliente | null;
}

export const ClienteModal: React.FC<ClienteModalProps> = ({
  isOpen,
  onClose,
  onSubmitSuccess,
  clienteToEdit,
}) => {
  const [tipoDocumento, setTipoDocumento] = useState<'DNI' | 'RUC' | 'CE' | 'PASAPORTE'>('DNI');
  const [documentoIdentidad, setDocumentoIdentidad] = useState('');
  const [nombre, setNombre] = useState('');
  const [apellido, setApellido] = useState('');
  const [email, setEmail] = useState('');
  const [telefono, setTelefono] = useState('');
  const [direccion, setDireccion] = useState('');
  const [tipoCliente, setTipoCliente] = useState<TipoCliente>(TipoCliente.REGULAR);

  // Programa de Fidelización "ClienteAmigo"
  const [esClienteAmigo, setEsClienteAmigo] = useState(false);
  const [codigoClienteAmigo, setCodigoClienteAmigo] = useState('');
  const [activo, setActivo] = useState(true);

  const [errors, setErrors] = useState<Record<string, string>>({});
  const [isSubmitting, setIsSubmitting] = useState(false);

  const generarCodigoClienteAmigo = () => {
    const randomSuffix = Math.floor(10000 + Math.random() * 90000);
    return `CA-${randomSuffix}`;
  };

  useEffect(() => {
    if (isOpen) {
      if (clienteToEdit) {
        setTipoDocumento((clienteToEdit.tipoDocumento as 'DNI' | 'RUC' | 'CE' | 'PASAPORTE') || 'DNI');
        setDocumentoIdentidad(clienteToEdit.documentoIdentidad || '');
        setNombre(clienteToEdit.nombre || '');
        setApellido(clienteToEdit.apellido || '');
        setEmail(clienteToEdit.email || '');
        setTelefono(clienteToEdit.telefono || '');
        setDireccion(clienteToEdit.direccion || '');
        setTipoCliente(clienteToEdit.tipoCliente || TipoCliente.REGULAR);
        setEsClienteAmigo(clienteToEdit.esClienteAmigo ?? false);
        setCodigoClienteAmigo(clienteToEdit.codigoClienteAmigo || '');
        setActivo(clienteToEdit.activo ?? true);
      } else {
        setTipoDocumento('DNI');
        setDocumentoIdentidad('');
        setNombre('');
        setApellido('');
        setEmail('');
        setTelefono('');
        setDireccion('');
        setTipoCliente(TipoCliente.NUEVO);
        setEsClienteAmigo(false);
        setCodigoClienteAmigo('');
        setActivo(true);
      }
      setErrors({});
      setIsSubmitting(false);
    }
  }, [isOpen, clienteToEdit]);

  const handleToggleClienteAmigo = (checked: boolean) => {
    setEsClienteAmigo(checked);
    if (checked) {
      if (!codigoClienteAmigo) {
        setCodigoClienteAmigo(generarCodigoClienteAmigo());
      }
    } else {
      setCodigoClienteAmigo('');
    }
  };

  const validate = (): boolean => {
    const reglaDocumento =
      tipoDocumento === 'DNI'
        ? [dni]
        : tipoDocumento === 'RUC'
          ? [ruc]
          : [longitud(8, 20), patron(/^[A-Za-z0-9]+$/, 'El documento solo puede contener letras y números.')];
    const newErrors = validarFormulario(
      { documentoIdentidad, nombre, apellido, email, telefono, direccion, codigoClienteAmigo },
      {
        documentoIdentidad: [obligatorio('El número de documento es obligatorio.'), ...reglaDocumento],
        nombre: [obligatorio('El nombre es obligatorio.'), maxLongitud(100)],
        apellido: [obligatorio('El apellido es obligatorio.'), maxLongitud(100)],
        email: [validarEmail],
        telefono: [validarTelefono],
        direccion: [maxLongitud(255)],
        codigoClienteAmigo: esClienteAmigo
          ? [obligatorio('El código de ClienteAmigo no puede estar vacío.'), maxLongitud(30)]
          : [],
      }
    );
    if (!newErrors.nombre && !newErrors.apellido && `${nombre.trim()} ${apellido.trim()}`.length > 150) {
      newErrors.nombre = 'El nombre completo (nombre y apellido) no puede exceder los 150 caracteres.';
    }

    setErrors(newErrors);
    return !tieneErrores(newErrors);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();

    if (!validate()) return;

    setIsSubmitting(true);
    setErrors({});

    try {
      if (clienteToEdit) {
        const updateData: UpdateClienteDTO = {
          tipoDocumento,
          documentoIdentidad: documentoIdentidad.trim(),
          nombre: nombre.trim(),
          apellido: apellido.trim(),
          email: email.trim() || undefined,
          telefono: telefono.trim() || undefined,
          direccion: direccion.trim() || undefined,
          tipoCliente,
          esClienteAmigo,
          codigoClienteAmigo: esClienteAmigo ? codigoClienteAmigo.trim() : undefined,
          activo,
        };
        await updateCliente(clienteToEdit.id, updateData);
      } else {
        const createData: CreateClienteDTO = {
          tipoDocumento,
          documentoIdentidad: documentoIdentidad.trim(),
          nombre: nombre.trim(),
          apellido: apellido.trim(),
          email: email.trim() || undefined,
          telefono: telefono.trim() || undefined,
          direccion: direccion.trim() || undefined,
          tipoCliente,
          esClienteAmigo,
          codigoClienteAmigo: esClienteAmigo ? codigoClienteAmigo.trim() : undefined,
          puntosFidelidad: esClienteAmigo ? 50 : 0,
          activo,
        };
        await createCliente(createData);
      }

      onSubmitSuccess();
      onClose();
    } catch (err: unknown) {
      const { campos, general } = procesarErrorApi(
        err,
        'Error al guardar el cliente. Verifica los datos ingresados.',
        { numeroDocumento: 'documentoIdentidad', nombreCompleto: 'nombre', numeroClienteAmigo: 'codigoClienteAmigo' },
        ['documentoIdentidad', 'nombre', 'apellido', 'email', 'telefono', 'direccion', 'codigoClienteAmigo']
      );
      setErrors({ ...campos, general });
    } finally {
      setIsSubmitting(false);
    }
  };

  const isEditing = Boolean(clienteToEdit);

  return (
    <AppDrawer
      isOpen={isOpen}
      onClose={onClose}
      title={isEditing ? 'Editar Ficha del Cliente' : 'Registrar Nuevo Cliente'}
      description="Padrón farmacéutico y fidelización ClienteAmigo"
      icon={User}
      onSubmit={handleSubmit}
      submitText={isEditing ? 'Guardar Cambios' : 'Registrar Cliente'}
      submitIcon={CheckCircle2}
      isSubmitting={isSubmitting}
      maxWidth="max-w-2xl"
    >
      <div className="space-y-4">
          {errors.general && (
            <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs flex items-start gap-2">
              <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
              <span>{errors.general}</span>
            </div>
          )}

          {/* Fila 1: Documento de Identidad y Tipo */}
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div>
              <Label className="mb-1.5 block">
                Tipo Doc. <span className="text-rose-500">*</span>
              </Label>
              <select
                value={tipoDocumento}
                onChange={(e) => setTipoDocumento(e.target.value as 'DNI' | 'RUC' | 'CE' | 'PASAPORTE')}
                className="w-full h-10 px-3.5 py-2 text-sm bg-white border border-slate-200 rounded-xl outline-hidden focus:border-[#319795] focus:ring-2 focus:ring-[#319795]/20 font-medium text-slate-800"
              >
                <option value="DNI">DNI (8 dígitos)</option>
                <option value="RUC">RUC (11 dígitos)</option>
                <option value="CE">Carnet Extranjería</option>
                <option value="PASAPORTE">Pasaporte</option>
              </select>
            </div>

            <div className="sm:col-span-2">
              <Label htmlFor="docIdentidad" className="mb-1.5 block">
                Número de Documento <span className="text-rose-500">*</span>
              </Label>
              <div className="relative">
                <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-slate-400">
                  <CreditCard className="w-4 h-4" />
                </div>
                <Input
                  id="docIdentidad"
                  value={documentoIdentidad}
                  onChange={(e) => {
                    setDocumentoIdentidad(e.target.value);
                    if (errors.documentoIdentidad) {
                      setErrors((prev) => ({ ...prev, documentoIdentidad: '' }));
                    }
                  }}
                  placeholder={tipoDocumento === 'DNI' ? 'Ej: 74218934' : 'Ej: 20601234567'}
                  className={`pl-9 ${errors.documentoIdentidad ? 'border-rose-400 focus:ring-rose-200' : ''}`}
                  autoFocus
                />
              </div>
              {errors.documentoIdentidad && (
                <p className="text-xs text-rose-600 mt-1 flex items-center gap-1">
                  <AlertCircle className="w-3.5 h-3.5 shrink-0" />
                  <span>{errors.documentoIdentidad}</span>
                </p>
              )}
            </div>
          </div>

          {/* Fila 2: Nombres y Apellidos */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <Label htmlFor="cliNombre" className="mb-1.5 block">
                Nombres <span className="text-rose-500">*</span>
              </Label>
              <Input
                id="cliNombre"
                value={nombre}
                onChange={(e) => {
                  setNombre(e.target.value);
                  if (errors.nombre) setErrors((prev) => ({ ...prev, nombre: '' }));
                }}
                placeholder="Ej: Elena Rosa"
                className={errors.nombre ? 'border-rose-400 focus:ring-rose-200' : ''}
              />
              {errors.nombre && (
                <p className="text-xs text-rose-600 mt-1 flex items-center gap-1">
                  <AlertCircle className="w-3.5 h-3.5 shrink-0" />
                  <span>{errors.nombre}</span>
                </p>
              )}
            </div>

            <div>
              <Label htmlFor="cliApellido" className="mb-1.5 block">
                Apellidos <span className="text-rose-500">*</span>
              </Label>
              <Input
                id="cliApellido"
                value={apellido}
                onChange={(e) => {
                  setApellido(e.target.value);
                  if (errors.apellido) setErrors((prev) => ({ ...prev, apellido: '' }));
                }}
                placeholder="Ej: Mendoza Paredes"
                className={errors.apellido ? 'border-rose-400 focus:ring-rose-200' : ''}
              />
              {errors.apellido && (
                <p className="text-xs text-rose-600 mt-1 flex items-center gap-1">
                  <AlertCircle className="w-3.5 h-3.5 shrink-0" />
                  <span>{errors.apellido}</span>
                </p>
              )}
            </div>
          </div>

          {/* Fila 3: Teléfono y Email */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <Label htmlFor="cliTelefono" className="mb-1.5 block">
                Teléfono / WhatsApp <span className="text-slate-400 lowercase font-normal">(opcional)</span>
              </Label>
              <div className="relative">
                <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-slate-400">
                  <Phone className="w-4 h-4" />
                </div>
                <Input
                  id="cliTelefono"
                  type="tel"
                  value={telefono}
                  onChange={(e) => setTelefono(e.target.value)}
                  placeholder="Ej: 987654321"
                  className={`pl-9 ${errors.telefono ? 'border-rose-400 focus:ring-rose-200' : ''}`}
                />
              </div>
              {errors.telefono && (
                <p className="text-xs text-rose-600 mt-1 flex items-center gap-1">
                  <AlertCircle className="w-3.5 h-3.5 shrink-0" />
                  <span>{errors.telefono}</span>
                </p>
              )}
            </div>

            <div>
              <Label htmlFor="cliEmail" className="mb-1.5 block">
                Correo Electrónico <span className="text-slate-400 lowercase font-normal">(opcional)</span>
              </Label>
              <div className="relative">
                <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-slate-400">
                  <Mail className="w-4 h-4" />
                </div>
                <Input
                  id="cliEmail"
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="Ej: cliente@correo.com"
                  className={`pl-9 ${errors.email ? 'border-rose-400 focus:ring-rose-200' : ''}`}
                />
              </div>
              {errors.email && (
                <p className="text-xs text-rose-600 mt-1 flex items-center gap-1">
                  <AlertCircle className="w-3.5 h-3.5 shrink-0" />
                  <span>{errors.email}</span>
                </p>
              )}
            </div>
          </div>

          {/* Fila 4: Dirección y Tipo de Cliente */}
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div className="sm:col-span-2">
              <Label htmlFor="cliDireccion" className="mb-1.5 block">
                Dirección Residencial <span className="text-slate-400 lowercase font-normal">(opcional)</span>
              </Label>
              <div className="relative">
                <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-slate-400">
                  <MapPin className="w-4 h-4" />
                </div>
                <Input
                  id="cliDireccion"
                  value={direccion}
                  onChange={(e) => setDireccion(e.target.value)}
                  placeholder="Ej: Av. Los Libertadores 450, Chiclayo"
                  className={`pl-9 ${errors.direccion ? 'border-rose-400 focus:ring-rose-200' : ''}`}
                />
              </div>
              {errors.direccion && (
                <p className="text-xs text-rose-600 mt-1 flex items-center gap-1">
                  <AlertCircle className="w-3.5 h-3.5 shrink-0" />
                  <span>{errors.direccion}</span>
                </p>
              )}
            </div>

            <div>
              <Label className="mb-1.5 block">
                Categoría Cliente <span className="text-rose-500">*</span>
              </Label>
              <select
                value={tipoCliente}
                onChange={(e) => setTipoCliente(e.target.value as TipoCliente)}
                className="w-full h-10 px-3.5 py-2 text-sm bg-white border border-slate-200 rounded-xl outline-hidden focus:border-[#319795] focus:ring-2 focus:ring-[#319795]/20 font-bold text-slate-800"
              >
                <option value={TipoCliente.BENEFICIARIO}>BENEFICIARIO (Convenio)</option>
                <option value={TipoCliente.REGULAR}>REGULAR (Frecuente)</option>
                <option value={TipoCliente.NUEVO}>NUEVO (Primer ingreso)</option>
              </select>
            </div>
          </div>

          {/* SECCIÓN ESPECIAL: PROGRAMA FIDELIZACIÓN "CLIENTEAMIGO" */}
          <div className="p-4 rounded-2xl bg-gradient-to-r from-teal-50/70 via-emerald-50/50 to-blue-50/50 border border-[#319795]/30 space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <div className="p-2 rounded-xl bg-[#319795] text-white shadow-xs">
                  <Sparkles className="w-4 h-4" />
                </div>
                <div>
                  <span className="text-sm font-black text-[#1a365d] flex items-center gap-1.5">
                    Programa "ClienteAmigo"
                    <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-[#319795] text-white uppercase tracking-wider">
                      Club Fidelidad
                    </span>
                  </span>
                  <p className="text-xs text-slate-500">
                    Otorga descuentos preferenciales y acumulación de puntos por compras
                  </p>
                </div>
              </div>

              <Switch
                checked={esClienteAmigo}
                onCheckedChange={handleToggleClienteAmigo}
              />
            </div>

            {esClienteAmigo && (
              <div className="pt-3 border-t border-[#319795]/20 space-y-3 animate-in fade-in slide-in-from-top-2 duration-200">
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 items-end">
                  <div>
                    <Label className="mb-1 block text-[#1a365d]">
                      Número Único ClienteAmigo
                    </Label>
                    <div className="flex items-center gap-2">
                      <Input
                        value={codigoClienteAmigo}
                        onChange={(e) => setCodigoClienteAmigo(e.target.value.toUpperCase())}
                        placeholder="Ej: CA-78421"
                        className="font-mono font-bold text-[#1a365d] border-[#319795]/40"
                      />
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => setCodigoClienteAmigo(generarCodigoClienteAmigo())}
                        className="shrink-0 text-[#319795]"
                      >
                        Regenerar
                      </Button>
                    </div>
              {errors.codigoClienteAmigo && (
                <p className="text-xs text-rose-600 mt-1 flex items-center gap-1">
                  <AlertCircle className="w-3.5 h-3.5 shrink-0" />
                  <span>{errors.codigoClienteAmigo}</span>
                </p>
              )}
                  </div>

                  <div className="p-2.5 rounded-xl bg-white/80 border border-[#319795]/20 text-[11px] text-slate-600 flex items-center gap-2">
                    <HeartHandshake className="w-5 h-5 text-[#319795] shrink-0" />
                    <span>
                      Al afiliar, recibe <strong>50 puntos iniciales</strong> y 10% de descuento preferencial.
                    </span>
                  </div>
                </div>
              </div>
            )}
          {/* Estado Activo */}
          <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-200/80 flex items-center justify-between">
            <div>
              <span className="text-xs font-bold text-slate-800 block">
                Cliente Activo en Sistema
              </span>
              <span className="text-[11px] text-slate-500">
                Habilitado para acumular puntos y compras en POS
              </span>
            </div>
            <Switch
              checked={activo}
              onCheckedChange={setActivo}
            />
          </div>
        </div>
      </div>
    </AppDrawer>
  );
};
