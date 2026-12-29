/** Roles that manage farms and sell. Buyers only use the marketplace and their orders. */
export const CAN_SELL = ['OWNER', 'ADMIN', 'FARMER'];

/** Roles that may give a buyer their money back. */
export const CAN_REFUND = ['OWNER', 'ADMIN'];
