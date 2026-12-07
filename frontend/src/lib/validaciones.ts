/**
 * Validaciones de formularios del lado del cliente.
 *
 * Cada validador recibe el valor del campo y devuelve el mensaje de error (en español)
 * o `null` si el valor es válido. Salvo `requerido`, todos los validadores consideran
 * válido un valor vacío, de modo que los campos opcionales se combinan así:
 *   [requerido, longitud(2, 50)]  -> obligatorio
 *   [email]                       -> opcional, pero si se ingresa debe ser válido
 *
 * Las reglas replican las restricciones del backend (Bean Validation en los DTO).
 */

import { esDniValido, esRucValido } from './documentoIdentidad';

export type Validador = (valor: unknown) => string | null;
export type ErroresFormulario = Record<string, string>;

// ---------------------------------------------------------------------------
// Utilidades internas
// ---------------------------------------------------------------------------

const texto = (valor: unknown): string =>
  valor === null || valor === undefined ? '' : String(valor).trim();

export const estaVacio = (valor: unknown): boolean => texto(valor) === '';

const aNumero = (valor: unknown): number => {
  if (typeof valor === 'number') return valor;
  const t = texto(valor);
  return t === '' ? NaN : Number(t);
};

/** Fecha local de hoy en formato yyyy-MM-dd. */
export const hoyIso = (): string => {
  const d = new Date();
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${mm}-${dd}`;
};

// ---------------------------------------------------------------------------
// Validadores genéricos
// ---------------------------------------------------------------------------

export const requerido: Validador = (valor) =>
  estaVacio(valor) ? 'Este campo es obligatorio.' : null;

/** Igual que `requerido` pero con un mensaje propio. */
export const obligatorio =
  (mensaje: string): Validador =>
  (valor) =>
    estaVacio(valor) ? mensaje : null;

/** Reemplaza el mensaje de error de un validador. */
export const conMensaje =
  (validador: Validador, mensaje: string): Validador =>
  (valor) =>
    validador(valor) ? mensaje : null;

export const longitud =
  (min: number, max: number): Validador =>
  (valor) => {
    const t = texto(valor);
    if (t === '') return null;
    if (t.length < min || t.length > max) {
      return min <= 1
        ? `Debe tener como máximo ${max} caracteres.`
        : `Debe tener entre ${min} y ${max} caracteres.`;
    }
    return null;
  };

export const maxLongitud =
  (max: number): Validador =>
  (valor) =>
    texto(valor).length > max ? `No puede exceder los ${max} caracteres.` : null;

export const patron =
  (regex: RegExp, mensaje: string): Validador =>
  (valor) => {
    const t = texto(valor);
    return t !== '' && !regex.test(t) ? mensaje : null;
  };

// ---------------------------------------------------------------------------
// Documentos y datos de contacto
// ---------------------------------------------------------------------------

export const dni: Validador = (valor) => {
  const t = texto(valor);
  if (t === '') return null;
  return esDniValido(t) ? null : 'El DNI debe tener exactamente 8 dígitos.';
};

export const ruc: Validador = (valor) => {
  const t = texto(valor);
  if (t === '') return null;
  if (!/^\d{11}$/.test(t)) return 'El RUC debe tener exactamente 11 dígitos.';
  return esRucValido(t) ? null : 'El RUC no es válido (prefijo o dígito verificador incorrecto).';
};

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

export const email: Validador = (valor) => {
  const t = texto(valor);
  if (t === '') return null;
  if (t.length > 100) return 'El correo no puede exceder los 100 caracteres.';
  return EMAIL_REGEX.test(t) ? null : 'Ingrese un correo electrónico válido.';
};

export const telefono: Validador = patron(
  /^[0-9+()\s-]{6,20}$/,
  'Teléfono inválido: use de 6 a 20 caracteres (dígitos, espacios, +, -, paréntesis).'
);

/** Nombres o apellidos de persona: letras (incluye tildes y ñ), espacios, apóstrofo, punto y guion. */
export const soloLetras: Validador = patron(
  /^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ' .-]+$/,
  'Solo se permiten letras y espacios.'
);

// ---------------------------------------------------------------------------
// Números
// ---------------------------------------------------------------------------

export const numeroPositivo: Validador = (valor) => {
  if (estaVacio(valor)) return null;
  const n = aNumero(valor);
  if (Number.isNaN(n)) return 'Ingrese un número válido.';
  return n > 0 ? null : 'Debe ser mayor a 0.';
};

export const numeroNoNegativo: Validador = (valor) => {
  if (estaVacio(valor)) return null;
  const n = aNumero(valor);
  if (Number.isNaN(n)) return 'Ingrese un número válido.';
  return n >= 0 ? null : 'No puede ser negativo.';
};

export const numeroMaximo =
  (max: number): Validador =>
  (valor) => {
    if (estaVacio(valor)) return null;
    const n = aNumero(valor);
    if (Number.isNaN(n)) return 'Ingrese un número válido.';
    return n <= max
      ? null
      : `No puede ser mayor a ${max.toLocaleString('es-PE', { maximumFractionDigits: 2 })}.`;
  };

export const entero: Validador = (valor) => {
  if (estaVacio(valor)) return null;
  const n = aNumero(valor);
  return Number.isInteger(n) ? null : 'Debe ser un número entero.';
};

export const enteroEnRango =
  (min: number, max: number): Validador =>
  (valor) => {
    if (estaVacio(valor)) return null;
    const n = aNumero(valor);
    if (!Number.isInteger(n)) return 'Debe ser un número entero.';
    return n >= min && n <= max ? null : `Debe estar entre ${min} y ${max.toLocaleString('es-PE')}.`;
  };

// ---------------------------------------------------------------------------
// Fechas
// ---------------------------------------------------------------------------

/** Fecha yyyy-MM-dd estrictamente posterior a hoy. */
export const fechaFutura: Validador = (valor) => {
  const t = texto(valor);
  if (t === '') return null;
  if (!/^\d{4}-\d{2}-\d{2}$/.test(t)) return 'Fecha inválida.';
  return t > hoyIso() ? null : 'La fecha debe ser posterior a hoy.';
};

// ---------------------------------------------------------------------------
// Credenciales y códigos
// ---------------------------------------------------------------------------

export const password: Validador = (valor) => {
  const t = valor === null || valor === undefined ? '' : String(valor);
  if (t === '') return null;
  if (t.length < 8 || t.length > 64) return 'La contraseña debe tener entre 8 y 64 caracteres.';
  if (!/[A-Za-z]/.test(t) || !/\d/.test(t)) {
    return 'La contraseña debe incluir al menos una letra y un número.';
  }
  return null;
};

export const username: Validador = patron(
  /^[a-zA-Z0-9._-]{3,50}$/,
  'Usuario inválido: de 3 a 50 caracteres (letras, números, punto, guion o guion bajo).'
);

export const codigoProducto: Validador = patron(
  /^[A-Za-z0-9._-]{2,50}$/,
  'Código inválido: de 2 a 50 caracteres (letras, números, punto, guion o guion bajo).'
);

// ---------------------------------------------------------------------------
// Orquestación
// ---------------------------------------------------------------------------

/** Ejecuta los validadores en orden y devuelve el primer error encontrado. */
export const validarCampo = (valor: unknown, reglas: Validador[]): string | null => {
  for (const regla of reglas) {
    const error = regla(valor);
    if (error) return error;
  }
  return null;
};

/**
 * Valida un conjunto de valores contra sus reglas.
 * Devuelve un mapa campo -> mensaje solo con los campos inválidos.
 */
export const validarFormulario = (
  valores: object,
  reglas: Record<string, Validador[]>
): ErroresFormulario => {
  const errores: ErroresFormulario = {};
  const mapa = valores as Record<string, unknown>;
  for (const campo of Object.keys(reglas)) {
    const error = validarCampo(mapa[campo], reglas[campo]);
    if (error) errores[campo] = error;
  }
  return errores;
};

export const tieneErrores = (errores: ErroresFormulario): boolean =>
  Object.values(errores).some(Boolean);

/** Quita el error de un campo (útil en onChange). */
export const sinError = (errores: ErroresFormulario, campo: string): ErroresFormulario => {
  if (!errores[campo]) return errores;
  const copia = { ...errores };
  delete copia[campo];
  return copia;
};

// ---------------------------------------------------------------------------
// Errores del backend
// ---------------------------------------------------------------------------

interface RespuestaErrorApi {
  response?: { data?: { message?: unknown; mensaje?: unknown; data?: unknown } };
  message?: unknown;
}

/**
 * Extrae el mapa de errores por campo que devuelve el backend en un 400:
 * `{ success:false, message:"...", data:{ campo:"mensaje" } }`.
 */
export const extraerErroresBackend = (error: unknown): ErroresFormulario | null => {
  const data = (error as RespuestaErrorApi)?.response?.data?.data;
  if (!data || typeof data !== 'object' || Array.isArray(data)) return null;
  const errores: ErroresFormulario = {};
  for (const [campo, mensaje] of Object.entries(data as Record<string, unknown>)) {
    if (typeof mensaje === 'string' && mensaje.trim()) errores[campo] = mensaje;
  }
  return Object.keys(errores).length > 0 ? errores : null;
};

/** Mensaje general del error de la API (o el texto por defecto). */
export const mensajeErrorApi = (error: unknown, porDefecto: string): string => {
  const e = error as RespuestaErrorApi;
  const msg = e?.response?.data?.message ?? e?.response?.data?.mensaje;
  if (typeof msg === 'string' && msg.trim()) return msg;
  return porDefecto;
};

export interface ErrorApiProcesado {
  /** Errores asignables a campos del formulario. */
  campos: ErroresFormulario;
  /** Mensaje general; incluye los errores de campos que el formulario no muestra. */
  general: string;
}

/**
 * Convierte un error de axios en errores por campo + mensaje general.
 *
 * @param alias          nombre de campo del backend -> nombre de campo del formulario
 * @param camposVisibles campos que el formulario muestra; el resto se listan en `general`
 */
export const procesarErrorApi = (
  error: unknown,
  porDefecto: string,
  alias: Record<string, string> = {},
  camposVisibles?: string[]
): ErrorApiProcesado => {
  const general = mensajeErrorApi(error, porDefecto);
  const backend = extraerErroresBackend(error);
  if (!backend) return { campos: {}, general };

  const campos: ErroresFormulario = {};
  const sueltos: string[] = [];
  for (const [campoBackend, mensaje] of Object.entries(backend)) {
    const campo = alias[campoBackend] ?? campoBackend;
    if (!camposVisibles || camposVisibles.includes(campo)) {
      campos[campo] = mensaje;
    } else {
      sueltos.push(mensaje);
    }
  }
  return {
    campos,
    general: sueltos.length > 0 ? `${general}: ${sueltos.join(' · ')}` : general,
  };
};
