import test from 'node:test';
import assert from 'node:assert/strict';
import {summary,num} from '../src/routeMath.js';
test('mixed routes: duration, arrival, fuel, tickets, total',()=>{
 const s=summary({start:'2026-12-10'},[{mode:'car',minutes:120,km:200,consumption:8,fuelPrice:2,ticketPrice:10},{mode:'plane',minutes:180,km:1000,ticketPrice:100}], [{days:1,hours:2},{days:0,hours:3},{days:0,hours:5}]);
 assert.equal(s.finalArrival,'2026-12-11 10:00');assert.equal(s.minutes,2340);assert.equal(s.fuel,16);assert.equal(s.fuelCost,32);assert.equal(s.ticketCost,110);assert.equal(s.cost,142);assert.equal(s.km,1200);
});
test('invalid numeric values do not produce Infinity',()=>{assert.equal(num('Infinity'),0);assert.equal(num(-1),0);assert.equal(num('8.5'),8.5);});
