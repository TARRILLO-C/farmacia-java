import api from './api';
import { MetodoPagoItem, CreateMetodoPagoDTO, ApiResponse } from '@/types';

/**
 * Servicio de métodos de pago (endpoint base: /metodos-pago).
 * Listar está permitido a todos los roles; crear, editar y desactivar solo al ADMIN.
 */

const desenvolver = <T,>(data: T | ApiResponse<T>): T => {
  if (data && typeof data === 'object' && 'data' in (data as ApiResponse<T>)) {
    return (data as ApiResponse<T>).data;
  }
  return data as T;
};

/** Lista los métodos de pago. Con `soloActivos` devuelve solo los que se pueden usar al vender. */
export const getMetodosPago = async (soloActivos = false): Promise<MetodoPagoItem[]> => {
  const response = await api.get<MetodoPagoItem[] | ApiResponse<MetodoPagoItem[]>>('/metodos-pago', {
    params: soloActivos ? { soloActivos: true } : undefined,
  });
  const lista = desenvolver(response.data);
  return Array.isArray(lista) ? lista : [];
};

export const createMetodoPago = async (dto: CreateMetodoPagoDTO): Promise<MetodoPagoItem> => {
  const response = await api.post<MetodoPagoItem | ApiResponse<MetodoPagoItem>>('/metodos-pago', dto);
  return desenvolver(response.data);
};

export const updateMetodoPago = async (id: number, dto: CreateMetodoPagoDTO): Promise<MetodoPagoItem> => {
  const response = await api.put<MetodoPagoItem | ApiResponse<MetodoPagoItem>>(`/metodos-pago/${id}`, dto);
  return desenvolver(response.data);
};

/** Baja lógica: el método deja de aparecer en el POS, pero las ventas antiguas lo conservan. */
export const desactivarMetodoPago = async (id: number): Promise<void> => {
  await api.delete(`/metodos-pago/${id}`);
};

/** Métodos que se muestran en el POS si el backend no responde (se envían por nombre). */
export const METODOS_PAGO_RESPALDO: MetodoPagoItem[] = [
  { id: 0, nombre: 'Efectivo', activo: true },
  { id: 0, nombre: 'Tarjeta de Crédito/Débito', activo: true },
  { id: 0, nombre: 'Yape', activo: true },
  { id: 0, nombre: 'Plin', activo: true },
];

/** Código que usa la caja (EFECTIVO, TARJETA, YAPE, PLIN, TRANSFERENCIA) a partir del nombre del método. */
export const codigoCajaDeMetodo = (nombre: string): string => {
  const n = nombre
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toUpperCase();
  if (n.includes('YAPE')) return 'YAPE';
  if (n.includes('PLIN')) return 'PLIN';
  if (n.includes('TARJETA')) return 'TARJETA';
  if (n.includes('TRANSFER')) return 'TRANSFERENCIA';
  if (n.includes('EFECTIVO') || n.includes('CONTADO')) return 'EFECTIVO';
  return n.replace(/[^A-Z0-9 ]/g, '').trim().slice(0, 50) || 'EFECTIVO';
};
