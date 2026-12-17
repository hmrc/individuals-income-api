/*
 * Copyright 2023 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.individualsincomeapi.domain.des

import play.api.libs.functional.syntax._
import play.api.libs.json._
import uk.gov.hmrc.domain.EmpRef
import uk.gov.hmrc.individualsincomeapi.domain.v1.Payment

import java.time.LocalDate

case class IpAddress(
  line1: Option[String] = None,
  line2: Option[String] = None,
  line3: Option[String] = None,
  line4: Option[String] = None,
  line5: Option[String] = None,
  postalCode: Option[String] = None,
  effectiveDate: Option[LocalDate] = None,
  addressType: Option[String] = None
)

object IpAddress {
  implicit val desReads: Reads[IpAddress] = (
    (__ \ "line1").readNullable[String] and
      (__ \ "line2").readNullable[String] and
      (__ \ "line3").readNullable[String] and
      (__ \ "line4").readNullable[String] and
      (__ \ "line5").readNullable[String] and
      (__ \ "postalCode").readNullable[String] and
      (__ \ "effectiveDate").readNullable[LocalDate] and
      (__ \ "addressType").readNullable[String]
  )(IpAddress.apply)
  implicit val apiWrites: Writes[IpAddress] = Json.writes[IpAddress]
}

case class IpPayment(
  paymentDate: LocalDate,
  totalPayInPeriod: Double,
  weekPayNumber: Option[Int] = None,
  monthPayNumber: Option[Int] = None
)
object IpPayment {
  given ipPaymentFormats: OFormat[IpPayment] = Json.format[IpPayment]
}

case class IpEmployment(
  payments: Seq[IpPayment],
  employerName: Option[String] = None,
  employerAddress: Option[IpAddress] = None,
  employerDistrictNumber: Option[String] = None,
  employerSchemeReference: Option[String] = None,
  employmentStartDate: Option[LocalDate] = None,
  employmentLeavingDate: Option[LocalDate] = None,
  employmentPayFrequency: Option[IpEmploymentPayFrequency.Value] = None
) {

  val employerPayeReference: Option[EmpRef] =
    (employerDistrictNumber, employerSchemeReference) match {
      case (Some(districtNumber), Some(schemeReference)) => Some(EmpRef(districtNumber, schemeReference))
      case _                                             => None
    }
}
object IpEmployment {
  given ipEmploymentFormats: OFormat[IpEmployment] = Json.format[IpEmployment]
}

object IpEmploymentPayFrequency extends Enumeration {
  type IpEmploymentPayFrequency = Value
  val W1, W2, W4, IO, IR, M1, M3, M6, MA = Value

  given ipEmploymentPayFrequencyFormat: Format[IpEmploymentPayFrequency] = Json.formatEnum(this)
}

case class IpEmployments(employments: Seq[IpEmployment])
object IpEmployments {
  given ipEmploymentFormats: OFormat[IpEmployments] = Json.format[IpEmployments]

  def toPayments(ipEmployment: IpEmployment): Seq[Payment] =
    ipEmployment.payments map { payment =>
      Payment(
        taxablePayment = payment.totalPayInPeriod,
        paymentDate = payment.paymentDate,
        employerPayeReference = ipEmployment.employerPayeReference,
        monthPayNumber = payment.monthPayNumber,
        weekPayNumber = payment.weekPayNumber
      )
    }
}
